package dqboss;

/**
 * Một khuôn chiêu dữ liệu, khai ở mod/res/dq2/modun/&lt;mã&gt;.json ("lop": "dqboss.MdXxx"). Mỗi khuôn một tệp dqboss/Md&lt;Tên&gt;.java,
 * có hàm tạo không tham số và KHÔNG giữ trạng thái trong trường: một đối tượng dùng chung cho mọi boss, trạng thái của lượt chiêu nằm trong
 * Chieu.Dien trả về. Báo trước ít nhất 24 tick qua Mau.bao; sát thương chỉ qua l.trung(t, p); vật tạo ra chỉ qua t.vat, t.vatBao, Ve;
 * dut() phải trả mọi thứ về như cũ.
 */
interface MoDun {
	Chieu.Dien dung(Tran t, LuotChieu l);
}
