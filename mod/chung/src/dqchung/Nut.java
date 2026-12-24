package dqchung;

/** Một nút bấm. id không dấu cách (để gõ lại được bằng lệnh); tat = hiện mờ, không bấm được. */
public record Nut(String id, String chu, boolean tat) {
	public Nut {
		if (!id.matches("[A-Za-z0-9_.:|-]{1,100}")) throw new IllegalArgumentException("id nut khong hop le: " + id);
	}

	public Nut(String id, String chu) {
		this(id, chu, false);
	}
}
