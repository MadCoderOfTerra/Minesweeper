# Minesweeper (Java Swing)

**Hướng dẫn khởi động & Giải thích phần Core**

*Nhóm Group Chud Nation: Bùi Gia Bảo, Võ Tuấn Kiệt, Trần Khánh Duy, Trần Quốc Bảo*

---

## 1. Cách khởi động trò chơi (Đơn giản nhất)

### Cách 1: Chạy bằng IntelliJ IDEA

- Mở thư mục project `Minesweeper` trong IntelliJ IDEA.
- Mở file `src/MinesweeperGUI.java`.
- Bấm nút **Run** (biểu tượng tam giác xanh) cạnh hàm `main` ở cuối file.

### Cách 2: Chạy bằng Terminal / PowerShell

Mở Terminal tại thư mục chứa 2 file `.java` (thư mục `src/`), sau đó chạy đúng 2 dòng lệnh:

```powershell
javac -encoding UTF-8 MinesweeperCore.java MinesweeperGUI.java
java MinesweeperGUI
```

> **Lưu ý về âm thanh:** Thư mục `sounds/` chứa 6 hiệu ứng `.wav` đặt ở thư mục gốc của project. Nếu chưa có thư mục `sounds/`, trò chơi vẫn mở và chạy bình thường không báo lỗi.

---

## 2. Cấu trúc thư mục & Vai trò từng file

| Tên file / thư mục | Vai trò chính |
| :--- | :--- |
| `src/MinesweeperCore.java` | Chứa toàn bộ luật chơi, dữ liệu bàn cờ, rải mìn, loang ô trống, cắm cờ, Chording, Undo và Gợi ý (Hint). |
| `src/MinesweeperGUI.java` | Hiển thị cửa sổ kiểu Windows Minesweeper cổ điển, nhận chuột/phím, đếm giờ, lưu Statistics và phát âm thanh. |
| `sounds/` | Chứa 6 file âm thanh ngắn (`.wav`): `click`, `flood`, `flag`, `boom`, `win`, `undo`. |

---

## 3. Giải thích phần Core (`MinesweeperCore.java`)

Phần lõi `MinesweeperCore.java` được tách hoàn toàn khỏi giao diện để cả nhóm dễ đọc và sửa đổi. Mọi luật chơi chạy xoay quanh 6 ý chính dưới đây.

### 3.1. Hai tấm bảng song song

Trò chơi luôn giữ 2 mảng 2 chiều cùng kích thước `rowCount x columnCount`:

- `mineAndNumberBoard`: Bảng đáp án ẩn. Giá trị `-1` là quả mìn, còn `0..8` là số lượng mìn nằm trong 8 ô xung quanh.
- `visibleBoard`: Bảng người chơi nhìn thấy trên màn hình, dùng các ký hiệu dễ nhớ dưới đây:

| Ký hiệu | Ý nghĩa trên màn hình |
| :---: | :--- |
| `*` | Ô chưa mở. |
| `_` | Ô trống đã mở (xung quanh không có mìn). |
| `1..8` | Ô số đã mở, cho biết số quả mìn kề cạnh. |
| `!` | Ô đã cắm cờ (khóa chuột trái để tránh bấm nhầm). |
| `?` | Ô đánh dấu nghi ngờ (vẫn mở được bằng chuột trái). |
| `@` | Quả mìn người chơi vừa bấm trúng. |
| `X` | Các quả mìn khác hiện ra khi kết thúc ván thua. |
| `/` | Ô cắm cờ nhầm (không có mìn) hiện ra khi kết thúc ván thua. |

### 3.2. Rải mìn sau phát bấm đầu tiên (`placeMinesAvoidingSafeZone`)

Khi bắt đầu ván mới (`Easy 9x9/10`, `Medium 16x16/40`, `Hard 16x30/99`), bảng mìn ban đầu hoàn toàn trống. Chỉ khi người chơi bấm ô đầu tiên thì hàm mới rải mìn ngẫu nhiên và **tránh hẳn vùng 3x3 xung quanh ô vừa bấm**. Nhờ vậy phát bấm đầu luôn an toàn và tự động mở ra một khoảng trống.

### 3.3. Mở ô & Loang vùng trống bằng Stack (`openCell` & `floodFillEmptyCells`)

- Bấm trúng ô số (`1..8`): chỉ mở đúng 1 ô số đó.
- Bấm trúng ô trống (`0`): dùng ngăn xếp `Stack` duyệt lan ra 8 hướng xung quanh để mở toàn bộ các ô `0` liền kề và dừng lại khi gặp viền số (giữ nguyên các ô đang cắm cờ `!`).
- Mở hết toàn bộ ô không có mìn (`remainingSafeCells == 0`): tự cắm cờ các mìn còn lại và báo thắng.

### 3.4. Cắm cờ chuột phải & 3 chế độ Chording (`toggleFlag` & `chordCell`)

Bấm chuột phải vào 1 ô chưa mở sẽ xoay vòng 3 trạng thái: **Chưa mở (`*`) -> Cắm cờ (`!`) -> Nghi ngờ (`?`) -> Chưa mở (`*`)**. Riêng **Chording** là thao tác mở nhanh: khi một ô số đã mở có **số cờ (`!`) xung quanh bằng đúng con số đó**, trò chơi có thể tự mở tất cả các ô chưa cắm cờ kề cạnh ô số đó.

| Chế độ trong Settings | Cách kích hoạt |
| :--- | :--- |
| `Auto (on flag)` | Ngay khi chuột phải cắm cờ (`!`), các ô số kề cạnh đã đủ cờ sẽ tự động mở các ô còn lại. |
| `1 - Single Click` | Bấm chuột trái 1 lần lên ô số đã mở (và đã đủ cờ) để mở nhanh. |
| `2 - Double Click` | Bấm đúp chuột trái lên ô số đã mở (và đã đủ cờ) để mở nhanh. |

### 3.5. 3 lượt Undo bằng Stack (`undoHistory` & `undoLastMove`)

- Trước mỗi lần mở ô (hoặc mở nhanh bằng Chording), chương trình tạo một bản sao độc lập của bàn hiển thị bằng `copyVisibleBoard()` rồi cất vào `Stack<BoardSnapshot>`.
- Mỗi ván có tối đa **3 lượt Undo**. Bấm Undo sẽ lấy bản lưu gần nhất ra để trả lại bàn cờ đúng như trước nước đi đó.
- Nếu lỡ bấm trúng mìn khi vẫn còn lượt Undo, trò chơi tạm dừng (chưa làm lộ các quả mìn khác) và cho chọn **Undo**, **New Game** hoặc **Give Up**. Khi hết lượt Undo mà trúng mìn mới kết thúc thua.

### 3.6. Cách hoạt động của nút Gợi ý (`findLogicalHint`) - Giải thích đơn giản

Nút **Hint** **không nhìn lén bảng mìn ẩn**. Nó chỉ đọc đúng các con số đang hiện trên màn hình (`visibleBoard`), suy luận giống hệt người chơi theo đúng 2 bước từ dễ đến khó:

**Bước 1: Đếm trực tiếp quanh 1 ô số**

- Nếu một ô số `1` đã có đủ `1` lá cờ `!` bên cạnh, thì mọi ô chưa mở còn lại chạm vào nó **chắc chắn AN TOÀN** (viền xanh lá).
- Nếu một ô số `2` chưa có cờ nào và quanh nó chỉ còn đúng `2` ô chưa mở, thì cả 2 ô đó **chắc chắn LÀ MÌN** (viền cam).

**Bước 2: So 2 ô số đứng sát nhau (khi Bước 1 chưa tìm ra)**

Hãy tưởng tượng một góc bàn cờ nhỏ chỉ gồm 2 hàng như hình dưới đây (`A`, `B`, `C` là 3 ô chưa mở):

| **A** *(chưa mở)* | **B** *(chưa mở)* | **C** *(chưa mở)* |
| :---: | :---: | :---: |
| **1** *(chạm A, B)* | **1** *(chạm A, B, C)* | **\_** *(trống)* |

- Ô số `1` bên trái chỉ chạm **A, B**, nghĩa là bên trong cặp `{A, B}` chắc chắn có **1 quả mìn**.
- Ô số `1` bên phải chạm cả **A, B, C**, nghĩa là trong cả 3 ô `{A, B, C}` cũng chỉ có tổng cộng **1 quả mìn**.
- Vì quả mìn duy nhất đã nằm trong `{A, B}` rồi, nên ô dư ra là **C chắc chắn AN TOÀN (`1 - 1 = 0` mìn)**.
- Tương tự, nếu ô bên phải là số `2` (tức `{A, B, C}` có 2 mìn) còn bên trái là `1` (tức `{A, B}` có 1 mìn), thì ô dư ra là **C chắc chắn LÀ MÌN (`2 - 1 = 1` mìn)**.

*Ghi chú: Nếu cả Bước 1 lẫn Bước 2 đều không kết luận chắc chắn được (tình huống buộc phải đoán), chương trình sẽ báo trung thực `No guaranteed logical move found.`*
