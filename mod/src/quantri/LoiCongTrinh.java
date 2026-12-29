package quantri;

/** Mixin StructureSetMixin bỏ một công trình vì mod ném lỗi mãi thì báo ở đây, để nút nạp thêm phân biệt với "chỗ này không có công trình". Theo từng luồng. */
public final class LoiCongTrinh {
	private static final ThreadLocal<Boolean> LOI = new ThreadLocal<>();

	private LoiCongTrinh() {}

	public static void bao() {
		LOI.set(true);
	}

	/** Có lỗi từ lần hỏi trước trên luồng này không; hỏi xong thì xoá. */
	static boolean lay() {
		boolean co = LOI.get() != null;
		LOI.remove();
		return co;
	}
}
