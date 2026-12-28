# DunDun (던던)

**PC·루팅·Shizuku·프록시 없이 휴대폰에서 바로 설정하는 안드로이드·갤럭시 핫스팟 테더링 APN(`dun`) 앱**

[![Latest Release](https://img.shields.io/github/v/release/ohseyong/dundun?label=APK%20%EB%8B%A4%EC%9A%B4%EB%A1%9C%EB%93%9C)](https://github.com/ohseyong/dundun/releases/latest)
[![Android 14+](https://img.shields.io/badge/Android-14%2B-3DDC84?logo=android&logoColor=white)](https://github.com/ohseyong/dundun/releases/latest)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Website](https://img.shields.io/badge/Website-seyong.me%2Fdundun-2457d6)](https://seyong.me/dundun/)

[English](README.en.md) · [최신 APK 받기](https://github.com/ohseyong/dundun/releases/latest) · [공식 소개 페이지](https://seyong.me/dundun/)

공유데이터를 다 써서 모바일 핫스팟이 느려지거나 막혔을 때, APN에 `dun` 유형을 추가해 핫스팟 트래픽이 일반 모바일 데이터 경로로 나가도록 설정하는 무료 오픈소스 안드로이드 앱입니다. 갤럭시(One UI, S 시리즈, Z 폴드·플립)와 SKT·KT·LG U+ 듀얼심 환경에 맞춰 만들었습니다.

이름 **DunDun(던던)** 은 핫스팟(Dial-Up Networking) APN 유형인 `dun`에서 따왔습니다.

<p>
  <img src="docs/screenshots/ko-steps.png" width="250" alt="DunDun 안드로이드 핫스팟 APN 설정 단계 화면">
  <img src="docs/screenshots/ko-code.png" width="250" alt="무선 디버깅 페어링 창 위에 표시되는 DunDun 6자리 코드 입력 알림">
  <img src="docs/screenshots/ko-done.png" width="250" alt="DunDun 유심별 APN dun 적용 결과 확인 화면">
</p>

## 주요 특징

- **PC·루팅·Shizuku 불필요**: 앱이 휴대폰의 무선 디버깅에 직접 연결해 모든 설정을 폰 안에서 끝냅니다.
- **프록시 없는 기본 핫스팟**: NetShare 같은 프록시 방식과 달리 휴대폰 기본 핫스팟을 그대로 씁니다. 노트북·태블릿에서 따로 설정할 것이 없고, 카카오톡 PC나 VPN 로그인 문제도 없습니다.
- **갤럭시 One UI · SKT 5G 자동 대응**: 일반 기기는 기존 인터넷 APN에 `dun`을 추가하고, 삼성 Android 16 이상 SKT 5G(`5g.sktelecom.com`) 기기는 [폴드8 실기기 사례](https://github.com/naijun0403/DunUnlocker/issues/15#issuecomment-6607856704)를 반영해 별도 APN을 자동 생성·선택합니다.
- **실제 우회 상태 확인**: APN 저장 여부뿐 아니라 시스템 데이터 프로필 반영 여부와 핫스팟 실제 연결 경로를 함께 확인해 **핫스팟 우회 연결됨** / **핫스팟 우회 설정 완료**로 알기 쉽게 보여 줍니다.
- **듀얼심 보호 & 원클릭 복구**: 모바일 데이터 유심만 안전하게 처리하며, 두 유심이 같은 APN을 공유하면 건드리지 않습니다. **원래대로 되돌리기**로 앱이 바꾼 설정과 새로 만든 APN을 깔끔하게 원복할 수 있습니다.
- **GitHub 자동 업데이트**: 설정에서 켜 두면 같은 서명 키로 검증된 새 정식 버전을 알아서 받아 설치합니다.

## 1.6.3 변경 사항

- 앱 안의 모든 안내 문구, 버튼 이름, 오류 메시지를 직관적이고 자연스러운 한국어·영어로 전면 다듬었습니다.
- **핫스팟 우회 설정 완료**와 **핫스팟 우회 연결됨**을 구분해 화면과 알림에 동일하게 표시합니다.
- SKT 5G(45005) 갤럭시 듀얼심 환경에서 유심 목록과 저장된 APN을 안전하게 대조하고 별도 APN을 자동 생성·전환합니다.

## 설치

- **지원 버전**: Android 14 이상 (Android 13 기기는 기존 1.5.2 버전을 유지하세요.)
- **설치 방법**: [최신 릴리스](https://github.com/ohseyong/dundun/releases/latest)에서 `dundun-*.apk`를 받아 설치합니다. 기존 사용자가 업데이트할 때는 앱을 삭제하지 말고 그대로 덮어 설치해야 복구 기록이 유지됩니다.

## 사용 방법

1. **개발자 옵션 켜기**: 앱에서 **[휴대전화 정보 열기]** 를 눌러 `소프트웨어 정보` → `빌드번호`를 7번 누릅니다.
2. **Wi‑Fi 연결 및 첫 페어링**: Wi‑Fi에 연결한 뒤 **[연결하고 바로 설정하기]** 를 누르고 알림을 허용합니다. 개발자 옵션에서 `무선 디버깅`을 켜고 글자 부분을 눌러 들어간 뒤, `페어링 코드로 기기 페어링` 화면을 띄운 채 알림창에서 DunDun 알림에 6자리 코드를 입력하면 설정이 시작됩니다. (설정을 바꾸지 않고 확인만 하려면 **[연결하고 상태만 보기]** 를 선택하세요.)
3. **이후 재사용**: 페어링은 처음 한 번만 하면 됩니다. 다음부터는 **[핫스팟 우회 설정하기]** 를 누르고 2분 안에 무선 디버깅을 켜면 자동으로 진행되며, 끝나면 무선 디버깅도 자동으로 꺼집니다.

설정을 바꾼 뒤에는 **[우회 상태 확인하기]** 나 결과 화면의 **[유심별 상세 보기]** 로 현재 APN과 시스템 프로필·핫스팟 경로를 확인할 수 있습니다.

<details>
<summary>단계별 스크린샷 보기 (11장)</summary>

순정 안드로이드 15 에뮬레이터 기준 화면입니다. 갤럭시 One UI는 메뉴 모양이 조금 다르지만 순서는 같습니다. 파란 상자가 누를 위치입니다.

**1. 개발자 옵션 켜기**

<table>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-01.webp" width="220" alt="앱에서 휴대전화 정보 열기 누르기"><br>앱에서 [휴대전화 정보 열기]를 누릅니다.</td><td width="33%" valign="top"><img src="docs/tutorial/tut-02.webp" width="220" alt="빌드번호 7번 연속 탭"><br>빌드번호를 7번 연속으로 누릅니다. 갤럭시는 소프트웨어 정보 안에 있습니다.</td></tr>
</table>

**2. 무선 디버깅 켜기**

<table>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-03.webp" width="220" alt="무선 디버깅 열기"><br>앱으로 돌아와 [무선 디버깅 열기]를 누릅니다.</td><td width="33%" valign="top"><img src="docs/tutorial/tut-04.webp" width="220" alt="개발자 옵션에서 무선 디버깅 선택"><br>개발자 옵션에서 무선 디버깅 항목을 누릅니다.</td><td width="33%" valign="top"><img src="docs/tutorial/tut-05.webp" width="220" alt="무선 디버깅 스위치 켜기"><br>무선 디버깅 사용을 켭니다.</td></tr>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-06.webp" width="220" alt="무선 디버깅 허용 누르기"><br>허용을 누릅니다. 자주 쓰는 Wi‑Fi라면 '항상 허용'을 체크합니다.</td></tr>
</table>

**3. 6자리 페어링 코드 입력**

<table>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-07.webp" width="220" alt="코드 입력 시작"><br>앱에서 페어링을 시작합니다.</td><td width="33%" valign="top"><img src="docs/tutorial/tut-08.webp" width="220" alt="페어링 코드로 기기 페어링 선택"><br>알림이 뜨면 '페어링 코드로 기기 페어링'을 누릅니다.</td><td width="33%" valign="top"><img src="docs/tutorial/tut-09.webp" width="220" alt="알림에서 코드 입력 누르기"><br>6자리 코드가 표시되면 창을 닫지 말고 알림의 [코드 입력]을 누릅니다.</td></tr>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-10.webp" width="220" alt="6자리 코드 입력 후 전송"><br>6자리 숫자를 입력하고 보냅니다.</td></tr>
</table>

**4. 핫스팟 확인**

<table>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-11.webp" width="220" alt="핫스팟 설정 열기 및 연결 확인"><br>[핫스팟 설정 열기]에서 핫스팟을 켜고 연결한 기기의 인터넷을 확인합니다.</td></tr>
</table>

</details>

## 자주 묻는 질문 (FAQ)

**Q. 공유데이터가 전혀 차감되지 않나요?**
통신사·요금제·펌웨어에 따라 다릅니다. 대부분의 통신사는 APN으로 테더링 트래픽을 구분하지만, 별도 방식으로 집계하는 요금제에서는 공유데이터가 차감될 수 있습니다. 처음 사용 시 통신사 앱(T월드, 마이KT, 당신의 U+)에서 잔여량 변화를 확인해 주세요.

**Q. 테더링 속도가 무제한으로 빨라지나요?**
아닙니다. 기본 데이터 제공량과 속도 제한(QoS)은 가입한 요금제 조건을 그대로 따릅니다.

**Q. NetShare 같은 테더링 우회 앱과 무엇이 다른가요?**
NetShare는 프록시 앱이라 연결하는 노트북·아이패드마다 프록시를 설정해야 하고 카카오톡 PC, 일부 메신저·게임·VPN이 동작하지 않습니다. DunDun은 휴대폰 APN만 바꾸므로 기본 모바일 핫스팟을 그대로 쓰며 연결 기기에서 설정할 것이 전혀 없습니다.

**Q. 갤럭시(One UI)에서만 되나요?**
Android 14 이상이면 설치할 수 있습니다. 다만 제조사나 통신사 정책에 따라 APN 수정이 제한되는 기기도 있습니다.

**Q. 듀얼심(SKT + KT 등)에서도 안전한가요?**
네. 현재 모바일 데이터로 지정된 유심만 대상으로 처리하며, 두 유심이 같은 APN 항목을 공유하는 경우에는 안전을 위해 변경하지 않습니다.

**Q. 원래대로 되돌릴 수 있나요?**
홈 화면의 **[원래대로 되돌리기]** 를 누르면 원래 기본 APN으로 복구하고, 앱이 새로 만든 APN도 함께 삭제합니다. 앱을 삭제하거나 데이터를 지우기 전에 먼저 되돌려 주세요.

## 보안 및 권한

- **100% 오픈소스**: 모든 소스 코드가 이 저장소에 공개되어 있습니다.
- **서버·광고·추적 없음**: 외부 통신은 GitHub에서 새 버전을 확인하고 APK를 받을 때뿐입니다.
- **서명 검증 업데이트**: 자동 업데이트는 같은 서명 키와 SHA-256 해시가 일치하는 APK만 설치합니다.
  - 서명 인증서 SHA-256: `4B:4B:E3:6B:A7:5E:D7:EA:5D:86:2D:23:8D:FC:C0:7A:10:0E:57:5C:19:49:75:05:D1:12:55:F9:17:F0:C1:66`
  - 검증 명령: `apksigner verify --print-certs dundun-*.apk`
- **무선 디버깅 자동 종료**: 작업이 끝나면 무선 디버깅을 자동으로 끄고 확인합니다.

| 권한 | 용도 |
|---|---|
| 인터넷 | GitHub 릴리스 확인·다운로드, 기기 내부 무선 디버깅 연결 |
| 네트워크 · Wi‑Fi 상태 / 멀티캐스트 | Wi‑Fi 연결 확인 및 기기 내부 무선 디버깅 포트 탐색 |
| 알림 | 페어링 코드 입력창과 작업 결과 안내 |
| 포그라운드 서비스 | 페어링·APN 설정 진행 중 작업 유지 |
| 앱 설치 요청 | 사용자가 켠 경우 GitHub 새 버전 설치 |
| 부팅 완료 · 절전 해제 | 자동 업데이트 정기 확인 예약 |

> 연락처, 위치, 사진·파일, 카메라, 마이크 권한은 요청하지 않습니다.

## 동작 원리

1. [libadb-android](https://github.com/MuntashirAkon/libadb-android)로 휴대폰의 무선 디버깅에 직접 페어링하고 연결합니다.
2. 연결된 로컬 셸에서 `am instrument --no-restart`로 앱 내부 브로커(`ApnBroker`)를 실행합니다.
3. 작업 중 셸의 `WRITE_APN_SETTINGS` 및 `READ_PRIVILEGED_PHONE_STATE` 권한을 일시 위임받아 APN을 안전하게 수정·생성하고, 변경 전 원본을 복구 기록에 저장합니다.
4. 시스템 기본 데이터 프로필과 현재 테더링 경로를 확인한 뒤 무선 디버깅을 끕니다.

## 주의 사항

통신사 약관에 따라 테더링 제한을 우회하면 회선 이용이 제한될 수 있습니다. 실제 핫스팟 연결과 공유데이터 차감 여부는 기기·통신사·요금제에 따라 다를 수 있습니다.

## 직접 빌드

```bash
JAVA_HOME=/path/to/jdk-17-or-later ./gradlew :app:assembleRelease
```

- 릴리스 빌드는 서명 설정 파일 `keystore.properties`가 필요합니다. 로컬 개발에는 `./gradlew :app:assembleDebug`를 사용하세요.

## 참고한 프로젝트

- [DunUnlocker](https://github.com/naijun0403/DunUnlocker): APN에 `dun`을 추가하는 방법을 처음 정리한 프로젝트입니다. DunDun은 같은 원리를 사용하되 코드를 새로 작성했습니다.
- [셔터사운드 제로](https://github.com/hoons1994/ShutterSoundZero): 설정 바로가기와 알림 코드 입력 UX를 참고했습니다.
- [libadb-android](https://github.com/MuntashirAkon/libadb-android), [Conscrypt](https://github.com/google/conscrypt), [Bouncy Castle](https://www.bouncycastle.org)를 사용합니다.

## 만든 사람의 다른 서비스

- 📶 **[알뜰폰 요금제 비교](https://excelkospi.ai/mvno?utm_source=dundun&utm_medium=github&utm_campaign=readme_mvno)** — 공유데이터가 자주 부족하다면 알뜰폰 요금제 비교가 빠릅니다. 6시간마다 공식 요금제를 수집해 할인 종료 후 요금과 1년 총액까지 한눈에 비교합니다.
- 📊 **[엑셀코스피](https://excelkospi.ai/?utm_source=dundun&utm_medium=github&utm_campaign=readme_promo)** — 엑셀 화면처럼 보이는 실시간 주식 시세 사이트입니다.

## 라이선스

[Apache License 2.0](LICENSE)
