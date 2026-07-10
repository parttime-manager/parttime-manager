# 배포 가이드 — PTManager

[문서 목차](../README.md)

Ubuntu EC2(`ubuntu` 접속, 서비스 계정 `ptmanager`, `/opt/ptmanager/ptmanager.jar`, 포트 8080)와 RDS PostgreSQL 18.7(`ptmanager` DB, `ddl-auto=none`, `baseline-on-migrate=false`) 기준의 수동 배포 제안 구성이다.

## GitHub Actions 배포

[Deploy backend](../../.github/workflows/deploy.yml)는 main에서 수동 실행한다. 먼저 EC2 서비스와 환경 파일을 아래 절차로 준비하고 RDS 스냅샷 및 이전 JAR과 신규 DB의 호환성을 확인한다. GitHub의 production 환경에 승인자와 main 브랜치 제한을 설정하고 `EC2_HOST`(호스트명), `EC2_SSH_KEY`(ubuntu 전용 키), `EC2_KNOWN_HOSTS`(별도로 확인한 서버 공개키 행)를 환경 시크릿으로 등록한다. 실행기에서 SSH 연결이 가능해야 한다.

테스트·빌드 후 승인된 JAR을 설치한다. 헬스체크 실패 시 직전 JAR을 복원하며 DB는 되돌리지 않는다. 최초 배포 실패 시 서비스를 중지한다. 배포가 성공해도 두 앱에서 [검증 기준](../development/verification.md)에 따라 실기기 동작을 확인한다.

## 준비

- 로컬(JDK 21, SSH 키)에서 CI(H2·Testcontainers PostgreSQL 18.7·Flyway 마이그레이션·API 계약)가 통과한 커밋을 준비한다.
- EC2(Java 21 `/usr/bin/java`, `curl`) 8080 인바운드는 ALB(HTTPS 443 → 8080)에만, SSH는 관리 IP에만, 비공개 RDS 5432는 EC2 보안 그룹에만 허용한다.

## EC2 초기 설정

```bash
sudo useradd --system --create-home --shell /usr/sbin/nologin ptmanager
sudo install -d -o ptmanager -g ptmanager -m 0755 /opt/ptmanager
sudo install -o root -g root -m 0600 /dev/null /etc/ptmanager.env
sudoedit /etc/ptmanager.env
```

`/etc/ptmanager.env` 예시(`JWT_SECRET`·`QR_SECRET`은 `openssl rand -hex 32` 등으로 서로 다르게 생성; `dev-only-` 접두사·공백뿐인 키·32바이트 미만 JWT 또는 QR 키·동일 키는 prod 기동 실패, `Asia/Seoul`은 출근·04:00 결근 배치 기준이며 API UTC 형식은 유지; OpenTelemetry 수집기가 있으면 `OTEL_EXPORTER_OTLP_ENDPOINT`를 선택적으로 추가):

```ini
SPRING_PROFILES_ACTIVE=prod
JAVA_TOOL_OPTIONS=-Duser.timezone=Asia/Seoul
SPRING_DATASOURCE_URL=jdbc:postgresql://<RDS_ENDPOINT>:5432/ptmanager
SPRING_DATASOURCE_USERNAME=<DB_USER>
SPRING_DATASOURCE_PASSWORD=<DB_PASSWORD>
JWT_SECRET=<JWT_RANDOM_SECRET>
QR_SECRET=<QR_RANDOM_SECRET>
FCM_ENABLED=false
S3_ENABLED=false
QR_MAX_AGE_SECONDS=60
# 선택: OTLP 트레이스 내보내기 활성화 시에만 설정
# OTEL_EXPORTER_OTLP_ENDPOINT=http://<OTEL_COLLECTOR>:4318
```

```bash
sudo tee /etc/systemd/system/ptmanager.service >/dev/null <<'UNIT'
[Unit]
Description=PTManager Backend
After=network-online.target
Wants=network-online.target

[Service]
User=ptmanager
WorkingDirectory=/opt/ptmanager
EnvironmentFile=/etc/ptmanager.env
ExecStart=/usr/bin/java -jar /opt/ptmanager/ptmanager.jar
SuccessExitStatus=143
Restart=on-failure
RestartSec=5

[Install]
WantedBy=multi-user.target
UNIT
sudo systemctl daemon-reload && sudo systemctl enable ptmanager
```

## 빌드·배포 및 헬스체크

DB 변경 전 RDS 스냅샷을 확인한다. 백엔드와 공통 모듈(`shared/`)이 모두 순수 Kotlin/JVM이므로 JDK 21이 설치된 어떤 환경(macOS·Linux)에서도 동일한 플랫폼 독립 JAR(`ptmanager.jar`)을 빌드해 EC2에 배포할 수 있다. 런타임에서는 `application-prod.yml`의 `spring.threads.virtual.enabled=true`로 Java 21 가상 스레드가 자동 활성화된다.

```bash
./gradlew clean build && \
scp -i <SSH_KEY_PATH> build/libs/ptmanager.jar ubuntu@<EC2_HOST>:/home/ubuntu/ptmanager.jar
ssh -i <SSH_KEY_PATH> ubuntu@<EC2_HOST>
```

```bash
bash <<'DEPLOY'
set -e
test -s /home/ubuntu/ptmanager.jar
sudo systemctl stop ptmanager
sudo install -o ptmanager -g ptmanager -m 0644 /home/ubuntu/ptmanager.jar /opt/ptmanager/ptmanager.jar
sudo systemctl start ptmanager
for attempt in $(seq 1 12); do
  if curl -fsS --max-time 5 http://127.0.0.1:8080/actuator/health | grep -q '"status":"UP"'; then exit 0; fi
  sleep 5
done
sudo journalctl -u ptmanager -n 100 --no-pager
exit 1
DEPLOY
```

`/actuator/health`(ALB 헬스체크 경로)는 DB 연결을 포함해 `UP`/`DOWN`을 반환한다. 롤백 시 이전 JAR이 적용된 Flyway 스키마와 호환되는지 확인한다.

## FCM·S3와 앱 연결

| 대상 | 설정·확인 |
| --- | --- |
| FCM | `FCM_ENABLED=true`, `FCM_CREDENTIALS_PATH=<JSON 경로>`(비우면 `GOOGLE_APPLICATION_CREDENTIALS`), 앱별 `employee/`·`employer/google-services.json` 배치 |
| S3·첨부 | `S3_ENABLED=true`, `S3_BUCKET=<버킷>`, `S3_REGION=ap-northeast-2`, `S3_PUBLIC_BASE_URL=<HTTPS 배포 URL>`(비우면 S3 URL, 무서명이므로 읽기 권한 별도 구성), EC2 IAM `notices/*` `s3:PutObject` 부여(스텁 URL은 재업로드 필요, 취소·삭제 시 S3 파일 미삭제) |
| OpenTelemetry | `OTEL_EXPORTER_OTLP_ENDPOINT` 미설정 시 OTLP 전송 비활성(로컬 무해), 설정 시 `<endpoint>/v1/traces`로 W3C 추적 스팬 전송. `OTEL_METRICS_EXPORT_ENABLED=true`도 설정하면 같은 수집기의 `/v1/metrics`로 지표를 보낸다. `http.server.requests`를 URI와 메서드로 묶어 근무 발행·출퇴근·대타 승인별 5xx 비율과 처리 시간 분포를 확인한다. |
| 두 앱 | `local.properties`에 `base.url=https://<API_DOMAIN>/` 설정 후 재빌드(인쇄 QR 사용 시 [QR 제약](../features/requirements.md#qr-출퇴근) 확인) |

### 앱 릴리스 서명

릴리스 빌드는 [Android 릴리스 설정](../../android-app/README.md#firebase와-릴리스)을 따르며, 서명 미설정 시 무서명 빌드된다(시크릿·`.jks`·`google-services.json` 커밋 금지).

| 로컬 속성 | 빌드 환경변수 | 설명 |
| --- | --- | --- |
| `keystore.path` / `keystore.password` | `KEYSTORE_PATH` / `KEYSTORE_PASSWORD` | 키스토어 절대 경로 / 비밀번호 |
| `key.alias` / `key.password` | `KEY_ALIAS` / `KEY_PASSWORD` | 키 별칭 / 비밀번호 |

```bash
keytool -genkeypair -keystore release.jks -alias <ALIAS> -keyalg RSA -keysize 2048 -validity 10000
```

## 운영 점검

```bash
sudo systemctl status ptmanager
sudo journalctl -u ptmanager -f
sudo systemctl restart ptmanager
```

`prod`는 시드 계정을 생성하지 않으므로 실계정으로 로그인·가입·QR·대타 푸시·첨부 조회를 확인한다.

| 증상 | 점검 |
| --- | --- |
| 기동 실패·헬스 `DOWN` | `journalctl -u ptmanager -n 200 --no-pager`, Java 21, `/etc/ptmanager.env`, RDS 보안 그룹·자격증명·Flyway, `DB_POOL_MAX`(20)·`DB_POOL_MIN`(5) |
| 푸시·첨부·앱 기동 실패 | FCM/S3 플래그·권한·토큰·URL 정책, 앱 HTTPS `base.url`·재빌드 |
| 출근·04:00 배치 시각 불일치 | `/etc/ptmanager.env`의 `-Duser.timezone=Asia/Seoul` 및 재시작 여부 |

## 운영 인수인계

| 상황 | 담당자가 수행할 일 | 확인·기록 |
|---|---|---|
| 배포 전 | 현재 버전, DB 백업 시점과 복원 담당자를 기록하고 복제 환경에서 V9를 적용한다 | Flyway 이력, 새 월 자료 저장·재조회 |
| 실기기 2대 | 사장 QR을 45초 이상 표시하고 직원 출퇴근, 만료 후 재발급, 대타 승인 후 앱 종료·재개를 시험한다 | 기종·OS, 푸시와 인박스의 대상·시각, 첨부 재조회 |
| 통신 단절 | 저장 직후 연결을 끊고 복구 후 기록을 먼저 조회한다. 출근이 반영됐으면 재전송하지 않는다 | 중복 거절, 기존 시각 보존, 월 자료 충돌 시 기기 입력 별도 보관 |
| 장애 | 새 쓰기를 중지하고 DB 상태와 영향을 확인한다. 코드 회귀는 이전 호환 JAR로 되돌린다 | 헬스와 로그인·조회 재검사, 발생·복구 시각 |
| 데이터 손상 | 원본을 보존하고 별도 격리 DB에 백업을 복원한다. 근태 건수·월 합계·저장 버전과 백업 이후 누락 범위를 대조한다 | 책임자 승인 후 접속 대상 전환, 영향과 복구 소요 기록 |

`bash .github/scripts/test_deploy.sh`는 모의 서비스에서 실패 시 이전 JAR 복귀를 확인한다. DB는 자동으로 되돌리지 않는다. [복구 테스트](../development/verification.md#운영-계획과-복구)의 가상 데이터 결과와 운영 환경 복구 훈련 기록을 구분한다.
