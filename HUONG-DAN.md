# Vu Tunnel Phone v1.0 — Hướng dẫn

APK cho điện thoại làm proxy 4G: chỉ cần chạy APK là phone tự hiện lên server,
proxy xuất ra dùng ngay. Không cần Termux, không cần gõ lệnh trên điện thoại.

## 0. Cần có trước

- VPS Ubuntu đã cài **1 trong 2** bản server:
  - **Vu Proxy Phone Manager v1.0** (có web 8080 + API) — khuyên dùng, vì APK
    tự đăng ký, tự lấy cổng, hiện Online trên web, xoay IP từ web được.
  - **Vu Tunnel Server Ubuntu v1.0** (chỉ SSH, không web/API) — APK vẫn chạy
    được nhưng phải nhập tay phone_id + cổng, phone hiện trên VPS qua
    `bash server/xem-phone.sh`.
- Điện thoại Android 7.0 trở lên (minSdk 24), có 4G.

## 1. Cài APK

Chép `vu-tunnel-phone-v1.0-debug.apk` vào điện thoại, bấm cài, cho phép
"Cài đặt ứng dụng không xác định" khi máy hỏi.

## 2. Điền thông tin (1 lần)

Mở app **Vu Tunnel Phone**:

| Ô | Điền gì |
|---|---|
| IP VPS | IP public VPS thuê, vd `103.101.161.101` |
| Cổng SSH | `22` (hoặc cổng SSH đã đổi trên VPS) |
| User SSH | `tunnel` |
| Cổng web server | `8080` nếu dùng Phone Manager; Tunnel Server thì để `8080` cũng được vì không dùng tới |
| API token | Token trong `server/config.env` của Phone Manager. Tunnel Server: để trống |
| Tên phone | `phone01` (phone 2 đặt `phone02`...) |
| User SOCKS5 | `vu` |
| Mật khẩu SOCKS5 | Chỉ chữ + số, vd `abc123` — không dùng `@@`, `:`, `/` |
| Phone ID / Cổng proxy | Để mặc định, app tự điền sau khi đăng ký được. Tunnel Server: nhập tay, vd `phone01` / `11080` |
| Xoay IP sau mỗi N phút | `0` = không tự xoay |

## 3. Thêm SSH key lên VPS (1 lần duy nhất cho mỗi phone)

Trong app bấm **"Sao chép SSH key"**, rồi:

- **Phone Manager:** trên VPS, dán key vào file authorized_keys của user tunnel:
  ```bash
  sudo -u tunnel bash -c 'echo "<key vua sao chep>" >> ~/.ssh/authorized_keys'
  ```
  (Nếu server dùng user khác làm tunnel thì thay `tunnel` bằng user đó.)
- **Tunnel Server:** trên VPS chạy:
  ```bash
  bash server/them-phone.sh phone01 1
  ```
  Nó hỏi key thì dán key vừa sao chép vào.

## 4. Chạy

Bấm **CHAY**. Màn hình hiện:

- `Da dang ky: phone01 cong 11081` (Phone Manager) hoặc `Dang chay - proxy: vu:abc123@VPS:11081`
- `IP hien tai: <IP 4G cua phone>`

Bấm **"Sao chép proxy"** lấy `vu:abc123@VPS:11081` — đó là proxy xuất ra,
dùng cho VMOS, trình duyệt, tool khác đều được.

Trên web Phone Manager (`http://VPS:8080`) phone hiện **Online**.
Trên Tunnel Server, kiểm tra bằng `bash server/xem-phone.sh`.

## 5. Xoay IP

- Trong app: bấm **XOAY IP NGAY**, hoặc đặt hẹn giờ (vd `30` phút).
- Trên web Phone Manager: bấm **Xoay ngay** ở phone đó.
- App bật chế độ máy bay 8 giây rồi tắt, đợi mạng về, báo IP mới.
- Máy không root: cần cấp quyền 1 lần qua ADB trên máy tính:
  ```bash
  adb shell pm grant vn.duyola.vutunnelphone android.permission.WRITE_SECURE_SETTINGS
  ```
  Nếu lệnh trên báo lỗi thì dùng Shizuku cấp quyền, hoặc root máy.
  Không cấp quyền thì app báo `FAIL: khong bat duoc che do may bay`.
- Nhà mạng có thể cấp lại IP cũ — app báo `CHUA DOI`, thử xoay lại sau vài phút.

## 6. Dừng

Bấm **DUNG** trong app. Muốn phone biến khỏi server thì xóa phone trên web
(Phone Manager) hoặc `bash server/xem-phone.sh` kiểm tra tunnel đã ngắt chưa.

## Lỗi hay gặp

- `Khong dang ky tu dong duoc` — server không phải Phone Manager, hoặc sai
  API token, hoặc web 8080 chưa mở trên firewall VPS. Nhập tay phone_id +
  cổng rồi bấm CHAY lại (chế độ thủ công, vẫn chạy proxy được).
- `Loi: ...` khi nối SSH — kiểm tra: key đã thêm lên VPS chưa, cổng 22 trên
  firewall VPS đã mở chưa, user SSH đúng chưa.
- Proxy nối được nhưng IP ra không phải 4G — kiểm tra phone có đang dùng
  WiFi không: tắt WiFi, chỉ bật 4G, rồi bấm CHAY lại.
- App bị hệ thống tắt khi khóa màn hình — vào Cài đặt > Pin > cho phép
  app chạy nền / không tối ưu pin cho Vu Tunnel Phone.
