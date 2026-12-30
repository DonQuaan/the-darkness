package dqboss;

import chung.Kiem;
import dq2nen.Kho2;
import dq2nen.loi.ThamSo;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Sổ cách phá, luật sân theo trận: chạy đúng hàm Tran gọi, với Dang giả ghi lại mọi việc nhận được. */
public class ThuBossTran {
	/** Mọi việc theo thứ tự xảy ra; Dang giả và người nghe DlNghe cùng ghi vào đây. */
	static final List<String> SO = new ArrayList<>();
	/** Tên việc mà Dang giả PhaHong phải ném lỗi. */
	static String nemO = "";
	/** Tên cách phá giả nhận cú bấm khối. */
	static String nhanBam = "";

	private static class Pha implements CachPha.Dang {
		final String ten;

		Pha(String ten) {
			this.ten = ten;
		}

		void ghi(String viec) {
			SO.add(ten + ":" + viec);
			if (ten.equals("hong") && viec.startsWith(nemO) && !nemO.isEmpty()) throw new IllegalStateException("co y");
		}

		@Override public void nhip(int tuoi) { ghi("nhip" + tuoi); }
		@Override public void danh(ServerPlayer p, DamageSource s, float st) { ghi("danh" + st); }
		@Override public void dinh(ServerPlayer p, boolean chan) { ghi("dinh" + chan); }
		@Override public InteractionResult cham(ServerPlayer p, InteractionHand tay, BlockHitResult o) {
			ghi("cham");
			return ten.equals(nhanBam) ? InteractionResult.SUCCESS : nhanBam.isEmpty() ? null : InteractionResult.PASS;
		}
		@Override public void chieu(String m, boolean mo) { ghi("chieu_" + m + mo); }
		@Override public void viec(String v, ServerPlayer p) { ghi("viec_" + v); }
		@Override public void don() { ghi("don"); }
	}

	private static class San implements LuatSan.Dang {
		final String ten;

		San(String ten) {
			this.ten = ten;
		}

		@Override public void nhip(int tuoi) { SO.add(ten + ":nhip" + tuoi); }
		@Override public void sangGd(int gd) { SO.add(ten + ":gd" + gd); }
		@Override public void chieu(String m, boolean mo) { SO.add(ten + ":chieu_" + m + mo); }
		@Override public void don() { SO.add(ten + ":don"); }
	}

	static class PhaLanh implements CachPha {
		@Override public Dang dung(Tran t, ThamSo p) { SO.add("lanh:dung" + p.nguyen("so")); return new Pha("lanh"); }
	}

	static class PhaHong implements CachPha {
		@Override public Dang dung(Tran t, ThamSo p) { SO.add("hong:dung"); return new Pha("hong"); }
	}

	static class PhaNoLucDung implements CachPha {
		@Override public Dang dung(Tran t, ThamSo p) { throw new IllegalStateException("co y"); }
	}

	static class SanMot implements LuatSan {
		@Override public Dang dung(Tran t, ThamSo p) { SO.add("mot:dung"); return new San("mot"); }
	}

	static class SanKhongDung implements LuatSan {
		@Override public Dang dung(Tran t, ThamSo p) { return null; }
	}

	static class SanHai implements LuatSan {
		@Override public Dang dung(Tran t, ThamSo p) { SO.add("hai:dung"); return new San("hai"); }
	}

	static int dem(String viec) {
		return Collections.frequency(SO, viec);
	}

	static void tep(Path goc, String loai, String ma, String chu) throws Exception {
		Files.createDirectories(goc.resolve(loai));
		Files.writeString(goc.resolve(loai).resolve(ma + ".json"), chu);
	}

	static LoaiBoss boss(String ma) {
		return new LoaiBoss(ma, "Thử", 400, 5, 8, 0.27, 1.5, LoaiBoss.Kieu.BO, 0x29B6F6, BossBarColor.BLUE, EntityTypes.ZOMBIE, l -> l.soGd = 3);
	}

	/** Trận có một người trong sân (hoặc sân vắng). Không có thế giới: DlTran chỉ đọc loai, gan, tuoi, xong. */
	static Tran tran(LoaiBoss l, List<ServerPlayer> gan) {
		Tran t = new Tran(l, UUID.randomUUID(), null, Vec3.ZERO);
		t.gan = gan;
		t.tuoi = 7;
		return t;
	}

	public static void main(String[] a) throws Exception {
		dayDang();
		Kiem.moGame();
		Path goc = Files.createDirectories(Path.of("kho-gia"));
		for (String[] x : new String[][] {{"lanh", "PhaLanh"}, {"hong", "PhaHong"}, {"no", "PhaNoLucDung"}, {"thieu", "KhongCoLopNay"}, {"nham", "SanMot"}})
			tep(goc, "cachpha", x[0], "{\"ma\":\"" + x[0] + "\",\"lop\":\"dqboss.ThuBossTran$" + x[1] + "\",\"so\":{\"so\":{\"mac\":2,\"tu\":1,\"den\":5}}}");
		for (String[] x : new String[][] {{"mot", "SanMot"}, {"hai", "SanHai"}})
			tep(goc, "luatsan", x[0], "{\"ma\":\"" + x[0] + "\",\"lop\":\"dqboss.ThuBossTran$" + x[1] + "\",\"so\":{}}");
		tep(goc, "boss", "thu_a", "{\"ma\":\"thu_a\",\"cach_pha\":[{\"ma\":\"thieu\",\"so\":{}},{\"ma\":\"no\"},{\"ma\":\"khong_khai\"},{\"ma\":\"nham\"},{\"ma\":\"hong\"},{\"ma\":\"lanh\",\"so\":{\"so\":4}}],"
			+ "\"luat_san\":[{\"ma\":\"mot\",\"so\":{}},{\"ma\":\"hai\",\"so\":{}}]}");
		for (String x : new String[] {"goc_khuat", "cot_sup"}) tep(goc, "luatsan", x, "{\"ma\":\"" + x + "\",\"lop\":\"dqboss.ThuBossTran$SanMot\",\"so\":{}}");
		tep(goc, "luatsan", "khong_dung", "{\"ma\":\"khong_dung\",\"lop\":\"dqboss.ThuBossTran$SanKhongDung\",\"so\":{}}");
		tep(goc, "boss", "thu_che", "{\"ma\":\"thu_che\",\"luat_san\":[{\"ma\":\"mot\"},{\"ma\":\"goc_khuat\"},{\"ma\":\"hai\"},{\"ma\":\"cot_sup\"},{\"ma\":\"khong_dung\"}]}");
		Kho2.nap(goc);
		new DlTran().dangKy();
		DlNghe.them(new DlNghe.NgheTran() {
			@Override public void batDau(Tran t) { SO.add("nghe:batDau"); }
			@Override public void nhip(Tran t, int tuoi) { SO.add("nghe:nhip" + tuoi); }
			@Override public void danh(Tran t, ServerPlayer p, DamageSource s, float st) { SO.add("nghe:danh" + st); }
			@Override public void dinh(Tran t, ServerPlayer p, boolean chan) { SO.add("nghe:dinh" + chan); }
			@Override public void sangGd(Tran t, int gd) { SO.add("nghe:gd" + gd); }
			@Override public void xong(Tran t) { SO.add("nghe:xong"); }
		});
		Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		ServerPlayer nguoi = (ServerPlayer) ((sun.misc.Unsafe) f.get(null)).allocateInstance(ServerPlayer.class); // chỉ cần một đối tượng để so, không gọi gì tới nó
		LoaiBoss loai = boss("thu_a");
		Kiem.dung("boss dựng ngoài 12 con gốc là boss dữ liệu", loai.laDuLieu() && !LoaiBoss.MOC_TINH.laDuLieu(), "");
		motTran(loai, nguoi);
		goNap(loai, nguoi);
		bamVaThoat(loai, nguoi);
		tatServer(loai, nguoi);
		cheChan(boss("thu_che"), nguoi);
		duLieuThat();
		Kiem.xong();
	}

	/** Dãy Dang riêng lẻ, chưa cần game. */
	static void dayDang() {
		int[] goi = new int[3], don = new int[3];
		DlTran.Day<Integer>[] giu = new DlTran.Day[1];
		DlTran.Day<Integer> d = giu[0] = new DlTran.Day<>(i -> {
			don[i]++;
			if (i == 0) giu[0].donHet(); // don gọi vòng lại chính dãy
			if (i == 1) throw new IllegalStateException("co y");
		});
		for (int i = 0; i < 3; i++) d.them(i);
		d.goi(i -> {
			goi[i]++;
			if (i == 1) throw new IllegalStateException("co y");
		});
		Kiem.dung("lỗi ở giữa thì chỉ gỡ cái ấy, cái sau vẫn được gọi", d.so() == 2 && goi[0] == 1 && goi[1] == 1 && goi[2] == 1, d.so());
		d.goi(i -> goi[i]++);
		Kiem.dung("cái đã gỡ không được gọi nữa", goi[1] == 1 && goi[2] == 2, goi[1]);
		d.donHet();
		d.donHet();
		Kiem.dung("mỗi cái dọn đúng một lần, kể cả khi don ném lỗi hay gọi vòng lại", don[0] == 1 && don[1] == 1 && don[2] == 1 && d.so() == 0, don[0] + " " + don[1] + " " + don[2]);
		DlTran.Day<Integer> e = new DlTran.Day<>(i -> don[i]++);
		for (int i = 0; i < 3; i++) e.them(i);
		int[] sau = new int[1];
		e.goi(i -> {
			if (i == 0) e.donHet();
			else sau[0]++;
		});
		Kiem.dung("trận kết thúc giữa lượt gọi thì các Dang sau không bị gọi khi đã dọn", sau[0] == 0, sau[0]);
	}

	static void motTran(LoaiBoss loai, ServerPlayer nguoi) {
		SO.clear();
		Tran t = tran(loai, List.of());
		DlTran.nhip(t);
		Kiem.dung("sân vắng thì chưa dựng", SO.isEmpty() && DlTran.dem(t)[0] == -1, SO);
		t.gan = List.of(nguoi);
		DlTran.nhip(t);
		Kiem.dung("có người thì dựng: bỏ khuôn thiếu lớp, khuôn hỏng, mã lạ, lớp nhầm loại; chỉ một luật sân", DlTran.dem(t)[0] == 2 && DlTran.dem(t)[1] == 1, DlTran.dem(t)[0] + " " + DlTran.dem(t)[1]);
		Kiem.dung("đúng thứ tự và đúng tham số", SO.equals(List.of("hong:dung", "lanh:dung4", "mot:dung", "nghe:batDau", "hong:nhip7", "lanh:nhip7", "mot:nhip7", "nghe:nhip7")), SO);

		SO.clear();
		DlNghe.phat(n -> n.chieu(t, "lao", true));
		DlNghe.viec(t, "tra_dan", nguoi);
		Kiem.dung("chieu tới cả hai loại, viec chỉ tới cách phá", SO.equals(List.of("hong:chieu_laotrue", "lanh:chieu_laotrue", "mot:chieu_laotrue", "hong:viec_tra_dan", "lanh:viec_tra_dan")), SO);

		SO.clear();
		DlTran.sangGd(t, 2);
		DamageSource cua = new DamageSource(Holder.direct(new DamageType("thu", 0)), nguoi), khong = new DamageSource(Holder.direct(new DamageType("thu", 0)));
		DlTran.danh(t, cua, 3.5f);
		DlTran.danh(t, cua, 0);
		DlTran.danh(t, khong, 9);
		Kiem.dung("sang giai đoạn và đánh trúng; đòn 0 máu hay không do người thì thôi", SO.equals(List.of("mot:gd2", "nghe:gd2", "hong:danh3.5", "lanh:danh3.5", "nghe:danh3.5")), SO);

		SO.clear();
		DlTran.sapDanh();
		DlTran.dinh(t, nguoi, true);
		DlTran.sapDanh();
		ServerLivingEntityEvents.AFTER_DAMAGE.invoker().afterDamage(nguoi, khong, 5, 0, true);
		DlTran.dinh(t, nguoi, false);
		DlTran.sapDanh();
		DlTran.dinh(t, nguoi, false);
		Kiem.dung("dính đòn không báo ngay giữa chiêu", SO.isEmpty(), SO);
		t.tuoi = 8;
		DlTran.nhip(t);
		Kiem.dung("nhịp kế báo đủ hai lần: trúng thường, đỡ trọn bằng khiên; hụt thì không", SO.subList(0, 6).equals(List.of("hong:dinhfalse", "lanh:dinhfalse", "nghe:dinhfalse", "hong:dinhtrue", "lanh:dinhtrue", "nghe:dinhtrue")) && SO.get(6).equals("hong:nhip8"), SO);

		SO.clear();
		nemO = "nhip";
		DlTran.nhip(t);
		nemO = "";
		DlTran.nhip(t);
		Kiem.dung("cách phá ném lỗi bị gỡ và dọn một lần, phần còn lại chạy tiếp", dem("hong:nhip8") == 1 && dem("hong:don") == 1 && dem("lanh:nhip8") == 2 && dem("mot:nhip8") == 2 && DlTran.dem(t)[0] == 1, SO);

		SO.clear();
		DlTran.doiLuatSan(t, 1);
		Kiem.dung("đổi luật sân: gỡ cũ trước, dựng mới sau, không đụng cách phá", SO.equals(List.of("mot:don", "hai:dung")) && DlTran.dem(t)[0] == 1 && DlTran.dem(t)[1] == 1, SO);
		SO.clear();
		DlTran.doiLuatSan(t, 2);
		DlTran.doiLuatSan(t, -1);
		Kiem.dung("không có luật thứ ấy thì giữ luật đang chạy", SO.isEmpty() && DlTran.dem(t)[1] == 1, SO);

		SO.clear();
		t.ketThuc();
		t.ketThuc();
		DlTran.xong(t);
		Kiem.dung("Tran.ketThuc dọn mỗi Dang và báo xong đúng một lần", SO.equals(List.of("lanh:don", "hai:don", "nghe:xong")) && DlTran.dem(t)[0] == -1, SO);
		SO.clear();
		DlTran.nhip(t);
		DlTran.sangGd(t, 3);
		DlNghe.phat(n -> n.chieu(t, "lao", false));
		Kiem.dung("trận xong rồi thì không dựng lại, không báo gì", SO.isEmpty(), SO);
	}

	static void goNap(LoaiBoss loai, ServerPlayer nguoi) {
		SO.clear();
		Tran t = tran(loai, List.of(nguoi));
		DlTran.nhip(t);
		DlTran.doiLuatSan(t, 1);
		SO.clear();
		t.roi(); // chunk gỡ nạp: Tran đặt SoTran.dangGo trong lúc này
		Kiem.dung("đang gỡ thực thể thì hoãn dọn", SO.isEmpty(), SO);
		DlTran.danh(t, new DamageSource(Holder.direct(new DamageType("thu", 0)), nguoi), 2);
		DlTran.nhip(t);
		Kiem.dung("boss đang vắng, sân vắng: im", SO.isEmpty(), SO);
		t.gan = List.of(nguoi);
		DlTran.nhip(t);
		Kiem.dung("boss có lại: dọn cũ xong mới dựng mới, giữ luật sân đã đổi, không báo bắt đầu lần hai",
			SO.equals(List.of("hong:don", "lanh:don", "hai:don", "hong:dung", "lanh:dung4", "hai:dung", "hong:nhip7", "lanh:nhip7", "hai:nhip7", "nghe:nhip7")), SO);
		SO.clear();
		DlTran.xong(t); // về lại từ đầu vì vắng người
		DlTran.nhip(t);
		Kiem.dung("trận làm lại từ đầu: báo xong rồi bắt đầu, về luật sân đầu", dem("nghe:xong") == 1 && dem("nghe:batDau") == 1 && dem("mot:dung") == 1 && dem("hai:don") == 1, SO);
		Tran b = tran(loai, List.of(nguoi));
		DlTran.nhip(b);
		SO.clear();
		DlTran.xong(t);
		Kiem.dung("hai trận cùng loài không dính nhau", DlTran.dem(b)[0] == 2 && DlTran.dem(b)[1] == 1 && dem("mot:don") == 1, SO);
		b.ketThuc();
	}

	/** Bấm khối, đỡ khiên ngoài đòn của boss, người dính đòn thoát trước nhịp kế. */
	static void bamVaThoat(LoaiBoss loai, ServerPlayer nguoi) throws Exception {
		Tran t = tran(loai, List.of(nguoi));
		Kiem.dung("trận chưa dựng thì bấm khối không ai nhận", DlTran.cham(t, nguoi, InteractionHand.MAIN_HAND, null) == InteractionResult.PASS, "");
		DlTran.nhip(t);
		SO.clear();
		nhanBam = "hong";
		InteractionResult dau = DlTran.cham(t, nguoi, InteractionHand.MAIN_HAND, null);
		Kiem.dung("cách phá đầu nhận cú bấm thì cái sau không được hỏi", dau == InteractionResult.SUCCESS && SO.equals(List.of("hong:cham")), SO);
		SO.clear();
		nhanBam = "lanh";
		nemO = "cham";
		InteractionResult sau = DlTran.cham(t, nguoi, InteractionHand.MAIN_HAND, null);
		nemO = "";
		Kiem.dung("cách phá ném lỗi lúc bấm bị gỡ, cái sau vẫn nhận", sau == InteractionResult.SUCCESS && SO.equals(List.of("hong:cham", "hong:don", "lanh:cham")), SO);
		nhanBam = "";
		Kiem.dung("trả null thì coi như không nhận", DlTran.cham(t, nguoi, InteractionHand.MAIN_HAND, null) == InteractionResult.PASS, "");

		DamageSource khac = new DamageSource(Holder.direct(new DamageType("thu", 0)));
		DlTran.sapDanh();
		DlTran.dinh(t, nguoi, false);
		ServerLivingEntityEvents.AFTER_DAMAGE.invoker().afterDamage(nguoi, khac, 5, 0, true); // đỡ mũi tên của quái thường
		DlTran.dinh(t, nguoi, false);
		SO.clear();
		DlTran.nhip(t);
		Kiem.dung("đỡ đòn không phải của boss thì không tính", SO.stream().noneMatch(x -> x.contains("dinh")), SO);

		DlTran.sapDanh();
		DlTran.dinh(t, nguoi, true);
		Field f = Entity.class.getDeclaredField("removalReason");
		f.setAccessible(true);
		f.set(nguoi, Entity.RemovalReason.UNLOADED_WITH_PLAYER);
		SO.clear();
		DlTran.nhip(t);
		f.set(nguoi, null);
		Kiem.dung("người dính đòn đã thoát thì không báo nữa, nhịp vẫn chạy", SO.equals(List.of("lanh:nhip7", "mot:nhip7", "nghe:nhip7")), SO);
		t.ketThuc();
	}

	/** Server tắt: việc dọn đang hoãn phải chạy nốt, rồi sổ tĩnh sạch. */
	static void tatServer(LoaiBoss loai, ServerPlayer nguoi) {
		Tran t = tran(loai, List.of(nguoi)), b = tran(loai, List.of(nguoi));
		DlTran.nhip(t);
		DlTran.nhip(b);
		SO.clear();
		t.roi();
		Kiem.dung("gỡ nạp xong vẫn chờ nhịp", SO.isEmpty(), SO);
		ServerLifecycleEvents.SERVER_STOPPING.invoker().onServerStopping(null);
		Kiem.dung("server tắt thì dọn nốt đúng một lần, trận kia không bị đụng", SO.equals(List.of("hong:don", "lanh:don", "mot:don")) && DlTran.dem(b)[0] == 2, SO);
		ServerLifecycleEvents.SERVER_STOPPED.invoker().onServerStopped(null);
		Kiem.dung("server tắt hẳn thì sổ trống", DlTran.dem(t)[0] == -1 && DlTran.dem(b)[0] == -1, "");
	}

	/** Tia chỉ bị khối chặn khi luật sân đang chạy là Góc Khuất hay Cột Sụp, theo đúng lúc sân đổi luật. */
	static void cheChan(LoaiBoss loai, ServerPlayer nguoi) {
		Tran t = tran(loai, List.of(nguoi)), goc = tran(LoaiBoss.MOC_TINH, List.of(nguoi));
		Kiem.dung("trận chưa dựng, boss gốc: không che", !DlTran.cheChan(t) && !DlTran.cheChan(goc), "");
		DlTran.nhip(t);
		StringBuilder ra = new StringBuilder().append(DlTran.cheChan(t));
		for (int thu = 1; thu < 5; thu++) {
			DlTran.doiLuatSan(t, thu);
			ra.append(' ').append(DlTran.cheChan(t));
		}
		Kiem.dung("đổi luật: thường, góc khuất, thường, cột sụp, luật dựng không được", ra.toString().equals("false true false true false"), ra);
		DlTran.doiLuatSan(t, 1);
		t.roi();
		Kiem.dung("boss đang gỡ nạp thì không che", !DlTran.cheChan(t), "");
		t.gan = List.of(nguoi); // gỡ nạp thì sổ người trong sân trống
		DlTran.nhip(t);
		Kiem.dung("dựng lại thì che như trước", DlTran.cheChan(t), "");
		t.ketThuc();
		Kiem.dung("trận xong thì không che", !DlTran.cheChan(t), "");
	}

	/** Tham số cách phá, luật sân của 150 boss thật đều dựng được từ khuôn đã khai. */
	static void duLieuThat() {
		Kiem.moKho();
		int so = 0, hong = 0;
		for (String ma : Kho2.tatCa("boss").keySet()) {
			so++;
			for (String[] x : new String[][] {{"cach_pha", "cachpha"}, {"luat_san", "luatsan"}})
				for (var o : dq2nen.loi.Json2.ds(Kho2.mot("boss", ma), x[0])) {
					var khai = Kho2.mot(x[1], o.get("ma").getAsString());
					try {
						new ThamSo(khai, o.getAsJsonObject("so"), 0);
					} catch (RuntimeException e) {
						hong++;
					}
				}
		}
		Kiem.dung("mọi mục cach_pha, luat_san của boss thật khớp khuôn", so >= 150 && hong == 0, so + " boss, " + hong + " hong");
	}
}
