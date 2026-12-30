package dq2nen;

import dqchung.Khoi;
import dqchung.LenhChoi;
import dqchung.Man;
import dqchung.ManHinh;
import dqchung.Nut;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerPlayer;

/**
 * Sổ Thắp Đêm: một cửa vào mọi trang của 2.0 (phím G, nút "Sổ Thắp Đêm", hoặc /so). Trang xếp theo nhóm; mỗi nhóm một màn danh sách.
 * Hệ thêm trang bằng trang(...), không đăng ký ManHinh riêng.
 */
public final class So2 {
	private record Trang(String ma, String nhom, String ten, String mon, BooleanSupplier khi, BiConsumer<ServerPlayer, Man> ve, BiConsumer<ServerPlayer, String> bam) {}

	private static final int MOI_MAN = 24;
	private static final Map<String, Trang> TRANG = new LinkedHashMap<>();

	private So2() {}

	static void dangKy() {
		LenhChoi.dang("so", (p, a) -> {
			if (a.length == 0 || !moTrang(p, a[0])) mo(p);
		}, So2::coMan);
		ManHinh.dangKy("so2", (p, n) -> bamMuc(p, n), p -> muc());
	}

	public static boolean coMan() {
		return Bat.co("so2") && TRANG.values().stream().anyMatch(t -> t.khi.getAsBoolean());
	}

	/** Mã trang [a-z0-9_.]; ve thêm khối và nút vào màn trống; bam nhận mã nút (trừ "so2.ve" là nút quay về, khung lo). */
	public static void trang(String ma, String nhom, String ten, String mon, BooleanSupplier khi, BiConsumer<ServerPlayer, Man> ve, BiConsumer<ServerPlayer, String> bam) {
		Trang t = new Trang(ma, nhom, ten, mon, khi, ve, bam);
		if (TRANG.putIfAbsent(ma, t) != null) throw new IllegalStateException("trang so dang ky hai lan: " + ma);
		ManHinh.dangKy("so2." + ma, (p, n) -> {
			if (n.equals("so2.ve")) mo(p);
			else if (t.khi.getAsBoolean()) bam.accept(p, n);
		}, p -> {
			Man m = new Man("so2." + ma, ten);
			if (t.khi.getAsBoolean()) ve.accept(p, m);
			else m.them(Khoi.dong("Trang này đang nghỉ."));
			return m.nut("so2.ve", "Quay về Sổ");
		});
	}

	public static boolean moTrang(ServerPlayer p, String ma) {
		Trang t = TRANG.get(ma);
		return t != null && t.khi.getAsBoolean() && ManHinh.mo(p, "so2." + ma);
	}

	public static void mo(ServerPlayer p) {
		ManHinh.mo(p, "so2");
	}

	private static Map<String, List<Trang>> nhom() {
		Map<String, List<Trang>> ra = new LinkedHashMap<>();
		for (Trang t : TRANG.values()) if (t.khi.getAsBoolean()) ra.computeIfAbsent(t.nhom, k -> new ArrayList<>()).add(t);
		return ra;
	}

	private static Man muc() {
		Man m = new Man("so2", "Sổ Thắp Đêm");
		int i = 0;
		for (var e : nhom().entrySet()) m.them(Khoi.the(e.getKey() + ": " + e.getValue().size() + " trang").mon(e.getValue().getFirst().mon).nut("nhom:" + i++ + ":0", "Mở"));
		if (i == 0) m.them(Khoi.dong("Chưa có trang nào mở."));
		// màn "viec" do entrypoint server đăng ký cùng lệnh /viec: chơi đơn không có thì đừng hiện nút bấm vào chẳng ra gì
		return LenhChoi.co("viec") ? m.nut("viec", "Giờ làm gì?") : m;
	}

	private static void bamMuc(ServerPlayer p, String n) {
		if (n.equals("viec")) ManHinh.mo(p, "viec");
		else if (n.equals("muc")) mo(p);
		else if (n.startsWith("trang:")) moTrang(p, n.substring(6));
		else if (n.startsWith("nhom:")) {
			String[] x = n.split(":");
			List<Map.Entry<String, List<Trang>>> ds = new ArrayList<>(nhom().entrySet());
			int i = Integer.parseInt(x[1]), tu = Integer.parseInt(x[2]);
			if (i >= ds.size()) {
				mo(p);
				return;
			}
			List<Trang> t = ds.get(i).getValue();
			Man m = new Man("so2", ds.get(i).getKey());
			for (Trang y : t.subList(Math.min(tu, t.size()), Math.min(t.size(), tu + MOI_MAN))) m.them(Khoi.muc(y.ten).mon(y.mon).nut("trang:" + y.ma, "Mở"));
			if (tu + MOI_MAN < t.size()) m.nut("nhom:" + i + ":" + (tu + MOI_MAN), "Trang sau");
			ManHinh.gui(p, m.nut(new Nut("muc", "Quay về Sổ")));
		}
	}
}
