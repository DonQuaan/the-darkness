package dqchung;

import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.context.CommandContext;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tự kiểm HoSo, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-hoso, kết quả ở log, dòng [Thu].
 * "ghi <tên>" và "soat <tên>" phục vụ bài thử lùi bản.
 */
final class TuKiemHoSo {
	private static final Logger LOG = LoggerFactory.getLogger("dqchung");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "HoSoThu";
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	private static int dem;
	private static int dat;
	private static int hong;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemHoSo() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			while (!VIEC.isEmpty()) {
				boolean xong = true;
				try {
					xong = VIEC.peek().chay(dem++);
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi", e);
				}
				if (!xong) return;
				VIEC.poll();
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-hoso")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS))
			.executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				dem = 0;
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})
			.then(Commands.literal("ghi").then(Commands.argument("ten", StringArgument.word()).executes(c -> {
				ServerPlayer p = nguoi(c);
				if (p == null) return 0;
				ghiBo(p);
				LOG.info("[Thu] da ghi bo gia tri vao {}", p.getGameProfile().name());
				return 1;
			})))
			.then(Commands.literal("soat").then(Commands.argument("ten", StringArgument.word()).executes(c -> {
				ServerPlayer p = nguoi(c);
				if (p == null) return 0;
				List<String> thieu = thieu(p);
				if (thieu.isEmpty()) LOG.info("[Thu] DAT bo gia tri con du");
				else LOG.info("[Thu] HONG thieu: {}", thieu);
				return thieu.isEmpty() ? 1 : 0;
			})))));
	}

	private static ServerPlayer nguoi(CommandContext<CommandSourceStack> c) {
		String ten = StringArgument.getString(c, "ten");
		ServerPlayer p = c.getSource().getServer().getPlayerList().getPlayerByName(ten);
		if (p == null) LOG.info("[Thu] HONG {} khong online", ten);
		return p;
	}

	/** Bộ giá trị cố định, ghi thẳng để hệ số bắt kịp không xen vào. */
	private static void ghiBo(ServerPlayer p) {
		HoSo.ghiSo(p, "thu.so", 1234567890123L);
		HoSo.ghiThuc(p, "thu.thuc", 0.125);
		HoSo.ghiChu(p, "thu.chu", "Đêm \"dài\" lắm");
		HoSo.nhanh(p, "thu").putInt("sau", 7);
		CompoundTag c = HoSo.cayGhi(p);
		c.putLong("tt", 4321);
		c.putLong("ttdoi", 98765);
		c.putLong("phut", 200);
	}

	/** Những gì của bộ ghiBo đã mất hoặc đổi. Phút chỉ tăng nên so từ 200. */
	private static List<String> thieu(ServerPlayer p) {
		List<String> ds = new ArrayList<>();
		if (HoSo.docSo(p, "thu.so") != 1234567890123L) ds.add("so");
		if (HoSo.docThuc(p, "thu.thuc") != 0.125) ds.add("thuc");
		if (!HoSo.docChu(p, "thu.chu").equals("Đêm \"dài\" lắm")) ds.add("chu");
		if (HoSo.cay(p).getCompoundOrEmpty("he").getCompoundOrEmpty("thu").getIntOr("sau", 0) != 7) ds.add("nhanh");
		if (HoSo.tanTinh(p) != 4321) ds.add("tt");
		if (HoSo.tanTinhCaDoi(p) != 98765) ds.add("ttdoi");
		if (HoSo.phut(p) < 200) ds.add("phut");
		return ds;
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static void lam(Viec v) {
		VIEC.add(i -> {
			v.chay();
			return true;
		});
	}

	/** Đợi tới khi điều kiện đúng, quá tối đa thì đi tiếp (bước kiểm sau đó sẽ thấy). */
	private static void doi(int toiDa, BooleanSupplier x) {
		VIEC.add(i -> x.getAsBoolean() || i >= toiDa);
	}

	private static boolean nem(Runnable r) {
		try {
			r.run();
			return false;
		} catch (IllegalArgumentException e) {
			return true;
		}
	}

	private static void lenhMc(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}

	private static String docTep(Path tep) {
		if (!Files.exists(tep)) return "";
		try {
			return Files.readString(tep);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void vao(MinecraftServer s) {
		lam(() -> lenhMc(s, "player " + TEN + " spawn at 0.5 101 0.5 facing 0 0 in minecraft:overworld in creative"));
		doi(400, () -> s.getPlayerList().getPlayerByName(TEN) != null);
		VIEC.add(i -> i >= 20);
	}

	private static void ra(MinecraftServer s) {
		lam(() -> lenhMc(s, "player " + TEN + " kill"));
		doi(200, () -> s.getPlayerList().getPlayerByName(TEN) == null);
		VIEC.add(i -> i >= 20);
	}

	private static void hen(MinecraftServer s) {
		java.util.function.Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		UUID[] id = new UUID[1];
		vao(s);
		lam(() -> {
			ServerPlayer p = ai.get();
			kiem("nguoi gia vao duoc", p != null, TEN);
			id[0] = p.getUUID();
			HoSo.gan(p).removeAttached(HoSo.LOAI);
			// đọc, ghi
			kiem("chua ghi thi 0 va rong, doc khong tao ho so", HoSo.docSo(p, "thu.so") == 0 && HoSo.docThuc(p, "thu.thuc") == 0 && HoSo.docChu(p, "thu.chu").isEmpty() && !HoSo.gan(p).hasAttached(HoSo.LOAI), HoSo.gan(p).getAttached(HoSo.LOAI));
			HoSo.ghiSo(p, "thu.so", -5);
			kiem("ghi roi doc so nguyen", HoSo.docSo(p, "thu.so") == -5, HoSo.docSo(p, "thu.so"));
			long moi = HoSo.congSo(p, "thu.so", 12);
			kiem("cong don tra gia tri moi va luu", moi == 7 && HoSo.docSo(p, "thu.so") == 7, moi);
			HoSo.ghiSo(p, "thu.tran", Long.MAX_VALUE - 1);
			long tren = HoSo.congSo(p, "thu.tran", 10);
			HoSo.ghiSo(p, "thu.tran", Long.MIN_VALUE + 1);
			long duoi = HoSo.congSo(p, "thu.tran", -10);
			kiem("cong don khong tran so", tren == Long.MAX_VALUE && duoi == Long.MIN_VALUE, tren + " " + duoi);
			HoSo.ghiThuc(p, "thu.thuc", 2.5);
			kiem("ghi roi doc so thuc", HoSo.docThuc(p, "thu.thuc") == 2.5, HoSo.docThuc(p, "thu.thuc"));
			kiem("so thuc khong huu han bi tu choi", nem(() -> HoSo.ghiThuc(p, "thu.thuc", Double.NaN)) && HoSo.docThuc(p, "thu.thuc") == 2.5, HoSo.docThuc(p, "thu.thuc"));
			HoSo.ghiChu(p, "thu.chu", "xin chào");
			kiem("ghi roi doc chuoi", HoSo.docChu(p, "thu.chu").equals("xin chào"), HoSo.docChu(p, "thu.chu"));
			HoSo.nhanh(p, "thu").putInt("sau", 3);
			kiem("nhanh con giu duoc du lieu", HoSo.nhanh(p, "thu").getIntOr("sau", 0) == 3, HoSo.nhanh(p, "thu"));
			// khoá
			for (String k : new String[] {"", "Thu.so", "thu so", "thu-so", "a".repeat(49)}) {
				boolean ok = nem(() -> HoSo.docSo(p, k)) && nem(() -> HoSo.ghiSo(p, k, 1)) && nem(() -> HoSo.congSo(p, k, 1))
					&& nem(() -> HoSo.docThuc(p, k)) && nem(() -> HoSo.ghiThuc(p, k, 1)) && nem(() -> HoSo.docChu(p, k))
					&& nem(() -> HoSo.ghiChu(p, k, "x")) && nem(() -> HoSo.nhanh(p, k));
				kiem("khoa sai bi tu choi o moi ham", ok, "'" + k + "'");
			}
			kiem("khoa dai 48 duoc nhan", !nem(() -> HoSo.ghiSo(p, "a".repeat(48), 1)), 48);
			// Tàn Tinh (người này 0 phút nên hệ số 1)
			kiem("vi rong thi khong tru duoc", !HoSo.truTanTinh(p, 1) && HoSo.tanTinh(p) == 0, HoSo.tanTinh(p));
			long them = HoSo.congTanTinh(p, 100, "thu");
			kiem("cong Tan Tinh vao vi va so ca doi", them == 100 && HoSo.tanTinh(p) == 100 && HoSo.tanTinhCaDoi(p) == 100, them);
			kiem("thieu 1 thi khong tru", !HoSo.truTanTinh(p, 101) && HoSo.tanTinh(p) == 100, HoSo.tanTinh(p));
			kiem("tru dung bang so du, ca doi giu nguyen", HoSo.truTanTinh(p, 100) && HoSo.tanTinh(p) == 0 && HoSo.tanTinhCaDoi(p) == 100, HoSo.tanTinh(p) + " " + HoSo.tanTinhCaDoi(p));
			kiem("so am bi tu choi", nem(() -> HoSo.congTanTinh(p, -1, "thu")) && nem(() -> HoSo.truTanTinh(p, -1)) && HoSo.tanTinh(p) == 0, HoSo.tanTinh(p));
			HoSo.congTanTinh(p, Long.MAX_VALUE, "thu");
			HoSo.congTanTinh(p, Long.MAX_VALUE, "thu");
			kiem("so rat lon thi kep tran, khong tran so", HoSo.tanTinh(p) == Long.MAX_VALUE && HoSo.tanTinhCaDoi(p) == Long.MAX_VALUE, HoSo.tanTinh(p) + " " + HoSo.tanTinhCaDoi(p));
			kiem("tru so rat lon dung bang", HoSo.truTanTinh(p, Long.MAX_VALUE) && HoSo.tanTinh(p) == 0, HoSo.tanTinh(p));
			// phút chơi thật
			long truoc = HoSo.phut(p);
			TreoMay.ep(id[0], false);
			HoSo.nhipPhut(s);
			long choi = HoSo.phut(p);
			TreoMay.ep(id[0], true);
			HoSo.nhipPhut(s);
			long treo = HoSo.phut(p);
			TreoMay.ep(id[0], null);
			kiem("phut choi: khong treo thi cong 1, treo thi khong", choi == truoc + 1 && treo == choi, truoc + " " + choi + " " + treo);
			heSoGia(p);
		});
		// thoát rồi vào lại
		lam(() -> {
			ServerPlayer p = ai.get();
			HoSo.gan(p).removeAttached(HoSo.LOAI);
			ghiBo(p);
			HoSo.BANG.remove(id[0]);
			Files.deleteIfExists(HoSo.tepBanSao(id[0]));
			for (Path t : cua(HoSo.thuMucGiu(), id[0])) Files.delete(t);
			for (Path t : cua(HoSo.thuMucTruocNhap(), id[0])) Files.delete(t);
		});
		ra(s);
		doi(200, () -> docTep(HoSo.tepBang()).contains("98765"));
		lam(() -> {
			HoSo.Dong d = HoSo.BANG.get(id[0]);
			String tep = docTep(HoSo.tepBang());
			kiem("bang tom tat co nguoi vua thoat", d != null && d.ten().equals(TEN) && d.ttdoi() == 98765 && d.phut() >= 200 && d.thay() > 0, d);
			kiem("bang tom tat xuong dia", tep.contains(id[0].toString()) && tep.contains("98765"), tep.length() + " ky tu");
		});
		vao(s);
		lam(() -> {
			List<String> thieu = thieu(ai.get());
			kiem("thoat roi vao lai con du du lieu", thieu.isEmpty(), thieu);
		});
		banSao(s, ai, id);
		xuatNhap(s, ai);
		// hồi sinh: cùng đường PlayerList.respawn của người chết thật, chỉ chép attachment copyOnDeath
		lam(() -> {
			ServerPlayer cu = ai.get();
			ghiBo(cu);
			ServerPlayer moi = s.getPlayerList().respawn(cu, false, Entity.RemovalReason.KILLED);
			moi.connection.player = moi;
			kiem("chet va hoi sinh con du du lieu", moi != cu && thieu(moi).isEmpty(), thieu(moi));
		});
		VIEC.add(i -> i >= 20);
		ra(s);
		lam(() -> {
			ServerPlayer p = ai.get();
			if (p != null) s.getPlayerList().remove(p); // sau hồi sinh có thể không còn là người giả của Carpet
			HoSo.BANG.remove(id[0]);
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		});
	}

	/** Bảng giả trong bộ nhớ, trả bảng thật ngay trong cùng tick nên không kịp ghi xuống đĩa. */
	private static void heSoGia(ServerPlayer p) {
		List<Long> bang = List.of(1200L, 1000L, 800L, 5L); // ba người cao nhất: mốc 1000
		long[][] nac = {{0, 20}, {499, 20}, {500, 15}, {799, 15}, {800, 10}, {5000, 10}};
		for (long[] n : nac) {
			double he = HoSo.heSo(bang, n[0], 180);
			kiem("he so bat kip o " + n[0] + "/1000", he == n[1] / 10.0, he);
		}
		kiem("179 phut thi he so 1", HoSo.heSo(bang, 0, 179) == 1, HoSo.heSo(bang, 0, 179));
		kiem("bang chua du ba nguoi thi he so 1", HoSo.heSo(List.of(1000L, 1000L), 0, 999) == 1, "2 nguoi");
		kiem("moc bang 0 thi he so 1", HoSo.heSo(List.of(0L, 0L, 0L), 0, 999) == 1, "0 0 0");
		Map<UUID, HoSo.Dong> that = new LinkedHashMap<>(HoSo.BANG);
		HoSo.BANG.clear();
		for (int k = 0; k < 3; k++) HoSo.BANG.put(UUID.randomUUID(), new HoSo.Dong("Gia" + k, 1000, 500, 1));
		HoSo.gan(p).removeAttached(HoSo.LOAI);
		HoSo.cayGhi(p).putLong("phut", 179);
		long chua = HoSo.congTanTinh(p, 10, "thu");
		HoSo.cayGhi(p).putLong("phut", 180);
		long du = HoSo.congTanTinh(p, 10, "thu");
		long vi = HoSo.tanTinh(p);
		HoSo.BANG.clear();
		HoSo.BANG.putAll(that);
		kiem("congTanTinh: chua du 180 phut nhan 1.0, du thi ap he so", chua == 10 && du == 20 && vi == 30, chua + " " + du + " " + vi);
	}

	/** Mọi tệp của một người trong một thư mục (tên bắt đầu bằng uuid). */
	private static List<Path> cua(Path dir, UUID id) throws IOException {
		if (!Files.isDirectory(dir)) return List.of();
		try (var ds = Files.list(dir)) {
			return ds.filter(t -> t.getFileName().toString().startsWith(id.toString())).sorted().toList();
		}
	}

	/** Các bản sao bị thay ở tệp giữ (<uuid>.cu-<lúc>.json). */
	private static List<Path> banCu(UUID id) throws IOException {
		return cua(HoSo.thuMucGiu(), id).stream().filter(t -> t.getFileName().toString().contains(".cu-")).toList();
	}

	/** Ghi ra tệp một hồ sơ chỉ có Tàn Tinh cả đời, hồ sơ trên người giữ nguyên. */
	private static void vietTep(ServerPlayer p, Path tep, long ttdoi) throws IOException {
		CompoundTag that = HoSo.gan(p).getAttached(HoSo.LOAI);
		HoSo.gan(p).removeAttached(HoSo.LOAI);
		HoSo.cayGhi(p).putLong("ttdoi", ttdoi);
		HoSo.xuat(p, tep);
		if (that == null) HoSo.gan(p).removeAttached(HoSo.LOAI);
		else HoSo.gan(p).setAttached(HoSo.LOAI, that);
	}

	/** Trạng thái một tệp và hồ sơ trên người, để đọc log là biết hỏng ở đâu. */
	private static String ta(Path tep, ServerPlayer p) {
		return tep + " co=" + Files.exists(tep) + " " + docTep(tep).length() + " ky tu, ho so rong=" + (p == null ? "vang" : HoSo.rong(p));
	}

	/** Bản sao lúc rời; xoá hồ sơ trên người là giả lập mã cũ đã bỏ attachment. */
	private static void banSao(MinecraftServer s, java.util.function.Supplier<ServerPlayer> ai, UUID[] id) {
		String[] cu = new String[1];
		lam(() -> {
			cu[0] = docTep(HoSo.tepBanSao(id[0]));
			kiem("roi thi co ban sao dung noi dung", cu[0].contains(id[0].toString()) && cu[0].contains("tt:4321L") && cu[0].contains("ttdoi:98765L") && cu[0].contains("thu.so"), ta(HoSo.tepBanSao(id[0]), ai.get()) + "; tep giu: " + ta(HoSo.tepGiu(id[0]), ai.get()));
			TreoMay.ep(id[0], true); // nhịp phút không được tạo lại hồ sơ giữa chừng
			HoSo.gan(ai.get()).removeAttached(HoSo.LOAI);
		});
		ra(s);
		lam(() -> kiem("ho so rong khong ghi de ban sao", !cu[0].isEmpty() && cu[0].equals(docTep(HoSo.tepBanSao(id[0]))), ta(HoSo.tepBanSao(id[0]), ai.get())));
		vao(s);
		lam(() -> {
			ServerPlayer p = ai.get();
			kiem("vao lai voi ho so trong thi khong tu nhap", !HoSo.gan(p).hasAttached(HoSo.LOAI), HoSo.cay(p));
			kiem("vao voi ho so trong thi ban sao duoc cat vao tep giu", !cu[0].isEmpty() && cu[0].equals(docTep(HoSo.tepGiu(id[0]))) && !Files.exists(HoSo.tepBanSao(id[0])), ta(HoSo.tepGiu(id[0]), p) + "; ban sao: " + ta(HoSo.tepBanSao(id[0]), p));
			HoSo.cayGhi(p).putLong("phut", 3); // chơi tiếp
		});
		ra(s);
		lam(() -> kiem("roi sau khi choi tiep khong lam mat tep giu", cu[0].equals(docTep(HoSo.tepGiu(id[0]))) && docTep(HoSo.tepBanSao(id[0])).contains("phut:3L"), ta(HoSo.tepGiu(id[0]), ai.get()) + "; ban sao: " + ta(HoSo.tepBanSao(id[0]), ai.get())));
		// vào với hồ sơ trống lần hai
		vao(s);
		lam(() -> HoSo.gan(ai.get()).removeAttached(HoSo.LOAI));
		ra(s);
		vao(s);
		lam(() -> {
			ServerPlayer p = ai.get();
			List<Path> cuHon = banCu(id[0]);
			kiem("vao trong lan hai: tep giu van la ban nhieu hon, ban kem hon duoc cat rieng", cu[0].equals(docTep(HoSo.tepGiu(id[0]))) && !Files.exists(HoSo.tepBanSao(id[0])) && cuHon.size() == 1 && docTep(cuHon.get(0)).contains("phut:3L"), ta(HoSo.tepGiu(id[0]), p) + "; ban sao: " + ta(HoSo.tepBanSao(id[0]), p) + "; ban cu: " + cuHon);
			lenhMc(s, "dq15-hoso nhap " + TEN + " bansao");
			List<String> thieu = thieu(p);
			kiem("nhap bansao tra lai du du lieu", thieu.isEmpty(), thieu);
			kiem("nhap tu tep giu xong thi tep giu doi ten", !Files.exists(HoSo.tepGiu(id[0])) && cu[0].equals(docTep(HoSo.tepDaNhap(id[0]))), ta(HoSo.tepDaNhap(id[0]), p) + "; tep giu: " + ta(HoSo.tepGiu(id[0]), p));
			// gõ lệnh lần hai: chỉ còn bản sao nhỏ ghi sau sự cố, không được đè lên hồ sơ vừa cứu
			vietTep(p, HoSo.tepBanSao(id[0]), 7);
			lenhMc(s, "dq15-hoso nhap " + TEN + " bansao");
			thieu = thieu(p);
			kiem("nhap bansao lan hai bi tu choi khi ho so da co du lieu", thieu.isEmpty() && cua(HoSo.thuMucTruocNhap(), id[0]).isEmpty(), thieu);
			lenhMc(s, "dq15-hoso nhap " + TEN + " bansao de");
			List<Path> truoc = cua(HoSo.thuMucTruocNhap(), id[0]);
			kiem("them 'de' thi nhap de, ho so bi thay duoc cat lai", HoSo.tanTinhCaDoi(p) == 7 && HoSo.tanTinh(p) == 0 && truoc.size() == 1 && docTep(truoc.get(0)).contains("ttdoi:98765L") && docTep(truoc.get(0)).contains("thu.so"), HoSo.cay(p) + "; " + truoc);
			// lùi bản lần hai: tệp giữ còn bản nhỏ chưa nhập, bản sao là bản lớn hơn; phút mới cộng trong cùng nhịp không được che mất việc soát
			for (Path t : cua(HoSo.thuMucGiu(), id[0])) Files.delete(t);
			vietTep(p, HoSo.tepGiu(id[0]), 100);
			vietTep(p, HoSo.tepBanSao(id[0]), 5000);
			HoSo.gan(p).removeAttached(HoSo.LOAI);
			TreoMay.ep(id[0], false);
			HoSo.CHO_SOAT.add(id[0]);
			HoSo.phutTruoc = 0;
			HoSo.cuoiNhip(s);
			List<Path> nho = banCu(id[0]);
			kiem("lui ban lan hai: ban sao lon hon len tep giu, ban nho duoc cat rieng", docTep(HoSo.tepGiu(id[0])).contains("ttdoi:5000L") && nho.size() == 1 && docTep(nho.get(0)).contains("ttdoi:100L") && !Files.exists(HoSo.tepBanSao(id[0])), ta(HoSo.tepGiu(id[0]), p) + "; ban cu: " + nho);
			kiem("nhip phut cung luc van chay sau khi soat", HoSo.phut(p) == 1, HoSo.cay(p));
			lenhMc(s, "dq15-hoso nhap " + TEN + " bansao");
			kiem("ho so chi co phut choi thi nhap bansao khong can 'de'", HoSo.tanTinhCaDoi(p) == 5000, HoSo.cay(p));
			// bản sao kém hơn tệp giữ: tệp giữ đứng yên, bản sao vẫn được cất chứ không bị lần rời sau đè
			for (Path t : cua(HoSo.thuMucGiu(), id[0])) Files.delete(t);
			vietTep(p, HoSo.tepGiu(id[0]), 5000);
			vietTep(p, HoSo.tepBanSao(id[0]), 100);
			HoSo.gan(p).removeAttached(HoSo.LOAI);
			HoSo.CHO_SOAT.add(id[0]);
			HoSo.cuoiNhip(s);
			nho = banCu(id[0]);
			kiem("ban sao kem hon tep giu: tep giu giu nguyen, ban sao cat rieng", docTep(HoSo.tepGiu(id[0])).contains("ttdoi:5000L") && nho.size() == 1 && docTep(nho.get(0)).contains("ttdoi:100L") && !Files.exists(HoSo.tepBanSao(id[0])), ta(HoSo.tepGiu(id[0]), p) + "; ban cu: " + nho);
			// trả lại bộ giá trị cho các bước sau
			for (Path t : cua(HoSo.thuMucGiu(), id[0])) Files.delete(t);
			for (Path t : cua(HoSo.thuMucTruocNhap(), id[0])) Files.delete(t);
			HoSo.gan(p).removeAttached(HoSo.LOAI);
			ghiBo(p);
			TreoMay.ep(id[0], null);
		});
	}

	private static void xuatNhap(MinecraftServer s, java.util.function.Supplier<ServerPlayer> ai) {
		lam(() -> {
			ServerPlayer p = ai.get();
			Path tep = HoSo.tepXuat(p.getUUID());
			Files.deleteIfExists(tep);
			CompoundTag goc = HoSo.cayGhi(p).copy();
			lenhMc(s, "dq15-hoso xuat " + TEN);
			String dung = docTep(tep);
			kiem("lenh xuat ghi tep", dung.contains("phienBan"), tep.getFileName());
			HoSo.gan(p).removeAttached(HoSo.LOAI);
			lenhMc(s, "dq15-hoso nhap " + TEN);
			kiem("lenh nhap tra dung du lieu da xuat", goc.equals(HoSo.gan(p).getAttached(HoSo.LOAI)), HoSo.gan(p).getAttached(HoSo.LOAI));
			// mỗi tệp hỏng phải bị từ chối, hồ sơ đang có giữ nguyên
			HoSo.ghiSo(p, "thu.moc", 1);
			CompoundTag nay = HoSo.cayGhi(p).copy();
			Map<String, String> xau = new LinkedHashMap<>();
			xau.put("tep cut", dung.substring(0, dung.length() / 2));
			xau.put("sai phien ban", dung.replace("\"phienBan\": 1", "\"phienBan\": 2"));
			xau.put("sai phien ban trong cay", dung.replace("v:1", "v:2"));
			xau.put("cua nguoi khac", dung.replace(p.getStringUUID(), UUID.randomUUID().toString()));
			xau.put("Tan Tinh am", dung.replace("tt:4321L", "tt:-1L"));
			xau.put("sai kieu", dung.replace("tt:4321L", "tt:\\\"nhieu\\\""));
			xau.put("cay cut", dung.replace("tt:4321L", "tt:{"));
			for (var e : xau.entrySet()) {
				Files.writeString(tep, e.getValue());
				String loi = HoSo.nhap(p, tep);
				kiem("tep nhap bi tu choi: " + e.getKey(), !e.getValue().equals(dung) && loi != null && nay.equals(HoSo.gan(p).getAttached(HoSo.LOAI)), loi);
			}
			Files.delete(tep);
		});
	}
}
