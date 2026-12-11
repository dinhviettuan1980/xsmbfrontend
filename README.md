# xsmbfrontend

## App Android (`android-app/`)

App WebView mở https://tuandv.id.vn/xsmb/ (luôn chạy bản web mới nhất, đăng nhập SSO ngay trong app),
thay cho bản Capacitor cũ trong `android/`. Cùng gói `com.tuandv.xsmb`, cùng debug key nên cài đè được.

```bash
cd android-app
JAVA_HOME=~/Library/Java/JavaVirtualMachines/jbr-17.0.14/Contents/Home ./gradlew assembleRelease
cp app/build/outputs/apk/release/app-release.apk ~/tuandv-landing/download/XSMB.apk   # rồi push repo tuandv
```
