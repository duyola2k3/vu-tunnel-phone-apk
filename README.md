# Vu Tunnel Phone v1.0 — APK

Chỉ cần chạy APK là phone tự đăng ký + hiện lên server, proxy xuất ra để dùng.

Không cần Termux nữa. APK chạy SOCKS5 + SSH tunnel hoàn toàn bằng Java
(JSch, không binary gốc — tránh lỗi `ET_EXEC` của ngrok/gost/frp trên Android).

## Cách chạy

1. Cài `vu-tunnel-phone-v1.0-debug.apk` lên điện thoại (cho phép cài từ file APK).
2. Mở app, điền:
   - **IP VPS**, cổng SSH (22), user SSH (`tunnel`)
   - **API token** — chỉ khi server là Vu Proxy Phone Manager (web 8080).
     Nếu server là Vu Tunnel Server Ubuntu (không có web/API) thì để trống
     token, nhập tay **Phone ID + cổng proxy** (vd `phone01`, `11080`).
   - Tên phone, user/mật khẩu SOCKS5 (chỉ chữ + số).
3. Bấm **"Sao chép SSH key"** — thêm key lên VPS **1 lần duy nhất**:
   - Phone Manager: dán key vào `~tunnel/.ssh/authorized_keys` trên VPS
     (hoặc tài khoản SSH đang dùng làm tunnel).
   - Tunnel Server: `bash server/them-phone.sh phone01 1` rồi dán key khi nó hỏi.
4. Bấm **CHAY**. App sẽ:
   - Đăng ký lên server qua API (Phone Manager) → lấy phone_id + cổng,
     hoặc dùng phone_id/cổng đã nhập tay (Tunnel Server).
   - Chạy SOCKS5 ở `127.0.0.1:1080` trong máy, nối SSH ngược lên VPS,
     mở cổng proxy trên VPS.
   - Gửi heartbeat 15 giây/lần, nhận lệnh xoay IP từ web.
5. Bấm **"Sao chép proxy"** để lấy `user:pass@VPS:cong` — xuất ra dùng ở đâu cũng được.

## Xoay IP

- Bấm **XOAY IP NGAY** trong app, hoặc hẹn giờ trong app, hoặc bấm "Xoay ngay" trên web.
- Xoay bằng chế độ máy bay 8 giây. Máy **không root** cần cấp quyền 1 lần qua ADB:
  `adb shell pm grant vn.duyola.vutunnelphone android.permission.WRITE_SECURE_SETTINGS`
  (thực ra quyền này cấp bằng `adb shell appops set --uid ... WRITE_SECURE_SETTINGS allow`
  hoặc dùng Shizuku — xem HUONG-DAN). Máy đã root thì app tự dùng `su`.
- Nếu nhà mạng cấp lại IP cũ thì app báo "CHUA DOI" — đó là do nhà mạng, không phải lỗi app.

## Đã test / chưa test

- Đã test: SOCKS5 (relay local + đúng/sai mật khẩu), API đăng ký Phone Manager
  (trả `phone01`, cổng 11081, `proxy_full`), APK ký v2/v3, `aapt2 dump badging`
  (package `vn.duyola.vutunnelphone`, v1.0, minSdk 24, targetSdk 28).
- **CHƯA test trên điện thoại thật**: chưa có máy nối vào máy này để cài.
  Cần test thật: cài APK, bấm CHAY, xem phone có Online trên web không,
  rồi dùng proxy đó lướt web xem IP ra có phải IP 4G của phone không.

## Build lại

Gradle daemon hiện không nói chuyện được với client trong sandbox này
(lỗi `Could not receive a message from the daemon`, đã thử Gradle 8.6/8.7,
JDK 17/21, `--no-daemon` — daemon vẫn chạy nhưng client tự ngắt sau ~5 giây).
Vì vậy dùng script build thủ công, không cần Gradle:

```bash
bash tai-thu-vien.sh   # tai JSch jar (file nhi phan, khong co san trong repo)
bash build-manual.sh
# ra: build-manual/vu-tunnel-phone-v1.0-debug.apk
```

Script dùng `aapt2` + `javac` + `d8` + `zipalign` + `apksigner` từ SDK 35.
JSch là file jar nhị phân nên không đẩy lên GitHub qua API được — chạy
`tai-thu-vien.sh` để tải về `app/libs/jsch-0.1.55.jar` trước khi build.
