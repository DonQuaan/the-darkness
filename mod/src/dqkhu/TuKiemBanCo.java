package dqkhu;

import dqchung.CongTac;
import dqchung.HoSo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm Bàn cờ và Rễ, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-khu-banco, kết quả ở log, dòng [Thu]. */
final class TuKiemBanCo {
	private static final Logger LOG = LoggerFactory.getLogger("dqkhu");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "KhuCoThu";
	private static final BanCo.O O1 = new BanCo.O(1, 0);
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

	/** Mọi thứ bài thử tráo đổi, để trả lại nguyên. */
	private record Cu(boolean khu, BanCo.So so, Path tep, Function<String, List<int[]>> vung, Function<String, List<int[]>> may,
		Function<String, List<int[]>> congTrinh, Re.Nha nha, Re.Vung vungGan, Re.Bam bam) {}

	private TuKiemBanCo() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			while (!VIEC.isEmpty()) {
				boolean xong = true;
				try {
					xong = VIEC.peek().chay(dem++);
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
				}
				if (!xong) return;
				VIEC.poll();
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-khu-banco")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				dem = 0;
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} khu-banco: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static void lam(Viec v) {
		VIEC.add(i -> {
			v.chay();
			return true;
		});
	}

	private static void cho(int tick) {
		VIEC.add(i -> i >= tick);
	}

	/** Đợi tới khi điều kiện đúng; quá hạn thì in HONG rồi đi tiếp. */
	private static void doi(String ten, int toiDa, BooleanSupplier x) {
		VIEC.add(i -> {
			if (x.getAsBoolean()) return true;
			if (i < toiDa) return false;
			kiem("qua han " + toiDa + " tick: " + ten, false, i);
			return true;
		});
	}

	private static void lenhMc(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}

	private static void nguonRong() {
		BanCo.cacVung = c -> List.of();
		BanCo.hopMay = c -> List.of();
		BanCo.hopCongTrinh = c -> List.of();
		Re.ganNha = (w, p, r) -> null;
		Re.vungGan = (w, p, r) -> false;
	}

	/** Bàn cờ trắng tâm (x,z), khởi tạo ngay trong tick này. */
	private static void banMoi(MinecraftServer s, int x, int z) {
		Re.goHet();
		BanCo.so = new BanCo.So();
		BanCo.datTam(x, z);
		BanCo.khoiTao(s);
	}

	private static List<Entity> vat(ServerLevel w, int x, int z) {
		return w.getEntities((Entity) null, new AABB(x - 2, w.getMinY(), z - 2, x + 3, w.getMaxY() + 40, z + 3), e -> e.entityTags().contains(Re.THE));
	}

	private static int soSan() {
		return (int) BanCo.so.o.values().stream().filter(o -> o.sang.equals("san")).count();
	}

	private static boolean san(int i, int j) {
		return BanCo.so.o.get(new BanCo.O(i, j)).sang.equals("san");
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		/* Chỗ đặt Rễ thử, cạnh người giả. */
		int rx = sinh.getX() + 4, rz = sinh.getZ() + 4;
		/* Tâm xa để khởi tạo không trùng chunk đang nạp. */
		int tx = sinh.getX() - 100_000, tz = sinh.getZ() - 100_000;
		Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		String vao = "player " + TEN + " spawn at " + (sinh.getX() + 0.5) + " " + (sinh.getY() + 1) + " " + (sinh.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in creative";
		Cu[] cu = new Cu[1];
		Path[] tam = new Path[1];
		Entity[] moCoi = new Entity[1];
		UUID[] id = new UUID[1];
		long[] tt = new long[1];
		String[] ghi = new String[1];

		lam(() -> {
			cu[0] = new Cu(CongTac.bat("khu"), BanCo.so, BanCo.tep, BanCo.cacVung, BanCo.hopMay, BanCo.hopCongTrinh, Re.ganNha, Re.vungGan, Re.bam);
			tam[0] = Files.createTempDirectory("dq-khu-co");
			Re.goHet();
			BanCo.tep = tam[0].resolve("khu.json");
			BanCo.so = new BanCo.So();
			nguonRong();
			CauHinh.doc(tam[0].resolve("khong-co.json"));
			CongTac.dat("khu", true);
			lenhMc(s, vao);
		});
		doi("nguoi gia vao", 400, () -> ai.get() != null);
		cho(40);

		// ---- bàn cờ ----
		lam(() -> {
			Re.goHet();
			BanCo.so = new BanCo.So();
			BanCo.datTam(tx, tz);
			int truoc = w.getChunkSource().getLoadedChunksCount();
			BanCo.khoiTao(s);
			int sau = w.getChunkSource().getLoadedChunksCount();
			long vanh1 = BanCo.so.o.values().stream().filter(o -> o.sau == 1).count(), vanh2 = BanCo.so.o.values().stream().filter(o -> o.sau == 2).count();
			boolean coNap = BanCo.so.o.values().stream().flatMap(o -> o.re.stream()).anyMatch(r -> w.getChunkSource().getChunkNow(r.x >> 4, r.z >> 4) != null);
			kiem("khong nap chunk", truoc == sau && !coNap, truoc + " -> " + sau);

			int c = CauHinh.canhO, x0 = tx - c / 2, z0 = tz - c / 2;
			boolean bien = new BanCo.O(0, 0).equals(BanCo.oCua(x0, z0)) && new BanCo.O(-1, -1).equals(BanCo.oCua(x0 - 1, z0 - 1))
				&& new BanCo.O(0, 0).equals(BanCo.oCua(x0 + c - 1, z0 + c - 1)) && new BanCo.O(1, 1).equals(BanCo.oCua(x0 + c, z0 + c))
				&& new BanCo.O(-2, 0).equals(BanCo.oCua(x0 - 2 * c, tz)) && BanCo.oCua(x0 - 2 * c - 1, tz) == null
				&& new BanCo.O(2, 0).equals(BanCo.oCua(x0 + 3 * c - 1, tz)) && BanCo.oCua(x0 + 3 * c, tz) == null;
			kiem("24 o, 8+16, bien o dung ca toa do am", x0 < 0 && z0 < 0 && BanCo.so.o.size() == 24 && vanh1 == 8 && vanh2 == 16 && bien, vanh1 + "+" + vanh2 + " " + bien);

			boolean dung = BanCo.so.o.entrySet().stream().allMatch(e -> e.getValue().re.size() == CauHinh.soRe[e.getValue().sau - 1]
				&& e.getValue().re.stream().allMatch(r -> r.x >= BanCo.gocX(e.getKey().i()) + 48 && r.x < BanCo.gocX(e.getKey().i()) + c - 48
					&& r.z >= BanCo.gocZ(e.getKey().j()) + 48 && r.z < BanCo.gocZ(e.getKey().j()) + c - 48));
			kiem("so Re 2 va 3, cach mep o 48 khoi", dung, dung);
			BanCo.ReSo r = BanCo.so.o.get(O1).re.get(0);
			int[] a = Re.chon(w, O1, 0, 0), b = Re.chon(w, O1, 0, 0);
			kiem("cho Re tat dinh theo hat", a[0] == r.x && a[1] == r.z && b[0] == r.x && b[1] == r.z, "");

			kiem("o khong ke bi tu choi", BanCo.moDuoc(O1) && !BanCo.moDuoc(new BanCo.O(1, 1)) && !BanCo.moDuoc(new BanCo.O(2, 0)) && !BanCo.moDuoc(new BanCo.O(0, 0)), "");
			BanCo.thapSang(O1);
			kiem("thap sang thi o ke mo duoc", BanCo.moDuoc(new BanCo.O(2, 0)) && BanCo.moDuoc(new BanCo.O(1, 1)) && !BanCo.moDuoc(O1) && BanCo.soSang() == 1, BanCo.soSang());

			// thêm công trình sau khởi tạo
			int gx = tx - c, h = 60;
			BanCo.hopCongTrinh = k -> List.of(new int[] {gx, h, tz, gx, h, tz});
			BanCo.khoiTao(s);
			kiem("sang san xet mot lan", BanCo.so.o.get(new BanCo.O(-1, 0)).sang.isEmpty(), BanCo.soSang());

			BanCo.cacVung = k -> List.of(new int[] {tx + c, tz + c, tx + c, tz + c});
			BanCo.hopMay = k -> List.of(new int[] {tx - 2 * c, h, tz, tx - 2 * c, h, tz});
			BanCo.hopCongTrinh = k -> List.of(new int[] {tx, h, tz + 2 * c, tx, h, tz + 2 * c});
			banMoi(s, tx, tz);
			kiem("sang san tu vung bao ve, may, cong trinh", soSan() == 3 && san(1, 1) && san(-2, 0) && san(0, 2), soSan());

			nguonRong();
			BanCo.cacVung = k -> List.of(new int[] {tx - 5000, tz - 5000, tx + 5000, tz + 5000});
			banMoi(s, tx, tz);
			kiem("sang san toi da 4, gan tam nhat", soSan() == 4 && BanCo.soSang() == 4 && san(1, 0) && san(-1, 0) && san(0, 1) && san(0, -1), soSan());
			nguonRong();

			ServerPlayer p = ai.get();
			int px = p.blockPosition().getX(), pz = p.blockPosition().getZ();
			banMoi(s, px, pz);
			boolean giua = BanCo.chim(p);
			banMoi(s, px - c, pz);
			boolean trong = BanCo.chim(p);
			BanCo.thapSang(O1);
			kiem("chim: o tam khong, o chim co, thap sang thi khong", !giua && trong && !BanCo.chim(p), giua + " " + trong);
		});

		// ---- lưu, đọc, hỏng ----
		lam(() -> {
			banMoi(s, tx, tz);
			BanCo.xongRe(O1, 0, "thu");
			BanCo.thapSang(new BanCo.O(0, 1));
			BanCo.OSo o = BanCo.oSo(O1);
			o.cong = 1;
			o.thu = true;
			o.tinh.add(UUID.randomUUID());
			o.re.get(1).y = 70;
			o.re.get(1).diem = 33;
			o.den = new BanCo.DenSo();
			o.den.x = tx;
			o.den.diem = 9;
			BanCo.no(UUID.randomUUID(), 7);
			ghi[0] = BanCo.ghi().toString();
			Files.deleteIfExists(BanCo.tep);
			BanCo.luu();
		});
		doi("tep khu.json duoc ghi", 200, () -> Files.exists(BanCo.tep));
		lam(() -> {
			BanCo.so = new BanCo.So();
			BanCo.doc();
			String lai = BanCo.ghi().toString();
			kiem("luu roi doc lai bang nhau", !BanCo.so.ngung && BanCo.so.daKhoiTao && lai.equals(ghi[0]), lai.length() + " / " + ghi[0].length());
		});
		cho(10);
		lam(() -> {
			Files.writeString(BanCo.tep, "{\"v\":1,\"o\":");
			BanCo.doc();
			Path hongTep = tam[0].resolve("khu.json.hong");
			kiem("tep hong: ngung he, co .hong", BanCo.so.ngung && Files.exists(hongTep) && !Files.exists(BanCo.tep), BanCo.so.ngung);
			BanCo.khoiTao(s);
			BanCo.luu();
		});
		cho(10);
		lam(() -> {
			boolean khong = !BanCo.so.daKhoiTao && !Files.exists(BanCo.tep);
			BanCo.doc();
			kiem("tep hong: khong tu khoi tao lai, ke ca lan mo sau", khong && BanCo.so.ngung, khong);
			Files.delete(tam[0].resolve("khu.json.hong"));
		});
		lam(() -> {
			Files.writeString(BanCo.tep, "{hong1");
			BanCo.doc();
			Files.writeString(BanCo.tep, "{hong2");
			BanCo.doc();
			Path hongTep = tam[0].resolve("khu.json.hong");
			String moiNhat = Files.readString(hongTep);
			List<Path> cu_ = new java.util.ArrayList<>();
			try (var ds = Files.newDirectoryStream(tam[0], "khu.json.hong.*")) {
				ds.forEach(cu_::add);
			}
			String banDau = cu_.size() == 1 ? Files.readString(cu_.get(0)) : "";
			kiem("hong hai lan: .hong la ban moi, ban hong truoc duoc giu", BanCo.so.ngung && moiNhat.equals("{hong2") && banDau.equals("{hong1"),
				moiNhat + " | " + cu_.size() + " " + banDau);
			Files.delete(hongTep);
			for (Path f : cu_) Files.delete(f);
		});

		// ---- thực thể ----
		lam(() -> {
			banMoi(s, tx, tz);
			BanCo.ReSo r = BanCo.oSo(O1).re.get(0);
			r.x = rx;
			r.z = rz;
		});
		doi("dung du 3 thuc the khi co nguoi gan", 200, () -> vat(w, rx, rz).size() == 3);
		lam(() -> {
			BanCo.O[] thay = new BanCo.O[1];
			Re.bam = (p, o, i) -> thay[0] = i == 0 ? o : null;
			Entity cham = vat(w, rx, rz).stream().filter(e -> e.getType() == EntityTypes.INTERACTION).findFirst().orElse(null);
			Entity khac = vat(w, rx, rz).stream().filter(e -> e.getType() == EntityTypes.TEXT_DISPLAY).findFirst().orElse(null);
			boolean dung = cham != null && Re.cham(ai.get(), cham), sai = khac != null && Re.cham(ai.get(), khac);
			kiem("cham tim dung Re", dung && !sai && O1.equals(thay[0]), thay[0]);
			moCoi[0] = EntityTypes.INTERACTION.create(w, EntitySpawnReason.COMMAND);
			moCoi[0].snapTo(sinh.getX() + 0.5, sinh.getY() + 1, sinh.getZ() + 0.5, 0, 0);
			moCoi[0].addTag(Re.THE);
			w.addFreshEntity(moCoi[0]);
		});
		cho(2);
		lam(() -> {
			kiem("thuc the mo coi bi xoa sau 2 tick", moCoi[0].isRemoved(), moCoi[0].isRemoved());
			ai.get().teleportTo(sinh.getX() + 200.5, sinh.getY() + 1, sinh.getZ() + 0.5);
		});
		doi("di xa thi go", 100, () -> vat(w, rx, rz).isEmpty());
		lam(() -> {
			kiem("di xa thi go", vat(w, rx, rz).isEmpty(), vat(w, rx, rz).size());
			ai.get().teleportTo(sinh.getX() + 0.5, sinh.getY() + 1, sinh.getZ() + 0.5);
		});
		doi("ve thi dung lai", 200, () -> vat(w, rx, rz).size() == 3);
		cho(60);
		lam(() -> {
			kiem("ve thi dung mot bo", vat(w, rx, rz).size() == 3, vat(w, rx, rz).size());

			// ---- dời và tan ----
			BanCo.ReSo r = BanCo.oSo(O1).re.get(0);
			Re.go(O1, 0);
			Re.ganNha = (lv, p, le) -> p.getX() == rx && p.getZ() == rz ? "co giuong" : null;
			Re.dung(w, O1, 0);
			kiem("co giuong thi Re doi", r.lan == 1 && (r.x != rx || r.z != rz) && !r.xong && vat(w, rx, rz).isEmpty(), "lan " + r.lan);
			nguonRong();

			BlockPos cho = new BlockPos(rx, r.y == BanCo.CHUA_Y ? sinh.getY() : r.y, rz);
			boolean sachDuoc = Re.kiemCho(w, cho);
			Re.vungGan = (lv, p, le) -> true;
			boolean vung = Re.kiemCho(w, cho);
			nguonRong();
			BanCo.hopMay = k -> List.of(new int[] {rx, 0, rz, rx, 0, rz});
			boolean may = Re.kiemCho(w, cho);
			nguonRong();
			BanCo.hopCongTrinh = k -> List.of(new int[] {rx, 0, rz, rx, 0, rz});
			boolean congTrinh = Re.kiemCho(w, cho);
			nguonRong();
			kiem("vung bao ve, may, cong trinh deu vuong", sachDuoc && !vung && !may && !congTrinh, sachDuoc + " " + vung + " " + may + " " + congTrinh);

			Re.ganNha = (lv, p, le) -> "co nha";
			long truoc = HoSo.tanTinh(ai.get());
			int lanTruocTan = 0;
			r.lan = 0;
			for (int i = 0; i <= Re.DOI_TOI_DA && !r.xong; i++) {
				lanTruocTan = r.lan;
				r.x = rx;
				r.z = rz;
				Re.soatCho(w, O1, 0);
			}
			kiem("het 16 lan thi tan, 0 TT", r.xong && r.cach.equals("tan") && r.lan == 16 && lanTruocTan == 16
				&& HoSo.tanTinh(ai.get()) == truoc && !BanCo.so.no.containsKey(ai.get().getUUID()), "lan " + r.lan + " " + r.cach);
			nguonRong();
		});

		// ---- công tắc tắt ----
		lam(() -> {
			banMoi(s, tx, tz);
			BanCo.ReSo r = BanCo.oSo(O1).re.get(0);
			r.x = rx;
			r.z = rz;
		});
		doi("dung lai truoc khi tat", 200, () -> vat(w, rx, rz).size() == 3);
		lam(() -> CongTac.dat("khu", false));
		cho(40);
		lam(() -> {
			kiem("tat giua chung: go thuc the", vat(w, rx, rz).isEmpty(), vat(w, rx, rz).size());
			BanCo.so = new BanCo.So();
			Files.deleteIfExists(BanCo.tep);
			BanCo.khoiTao(s);
			BanCo.luu();
		});
		cho(30);
		lam(() -> {
			kiem("tat: khong tao khu.json, khong thuc the", !BanCo.so.daKhoiTao && !Files.exists(BanCo.tep) && vat(w, rx, rz).isEmpty() && BanCo.soSang() == 0, Files.exists(BanCo.tep));

			// ---- nợ ----
			CongTac.dat("khu", true);
			banMoi(s, tx, tz);
			id[0] = ai.get().getUUID();
			tt[0] = HoSo.tanTinh(ai.get());
			lenhMc(s, "player " + TEN + " kill");
		});
		doi("nguoi gia ra", 200, () -> ai.get() == null);
		lam(() -> {
			BanCo.no(id[0], 10);
			kiemNo(id[0]);
			lenhMc(s, vao);
		});
		doi("nguoi gia vao lai", 400, () -> ai.get() != null);
		cho(10);
		lam(() -> {
			long co = HoSo.tanTinh(ai.get());
			kiem("no: tra mot lan sau khi vao", co == tt[0] + 10 && !BanCo.so.no.containsKey(id[0]), tt[0] + " -> " + co);
			HoSo.truTanTinh(ai.get(), Math.max(0, co - tt[0]));
		});

		// ---- dọn ----
		lam(() -> {
			Re.goHet();
			lenhMc(s, "player " + TEN + " kill");
		});
		doi("nguoi gia roi di", 200, () -> ai.get() == null);
		lam(() -> {
			Re.goHet();
			Cu c = cu[0];
			BanCo.so = c.so();
			BanCo.tep = c.tep();
			BanCo.cacVung = c.vung();
			BanCo.hopMay = c.may();
			BanCo.hopCongTrinh = c.congTrinh();
			Re.ganNha = c.nha();
			Re.vungGan = c.vungGan();
			Re.bam = c.bam();
			CongTac.dat("khu", c.khu());
			CauHinh.doc(DqKhu.tepCauHinh());
		});
		cho(40); // đợi luồng đĩa ghi xong vào thư mục tạm
		lam(() -> {
			try (var ds = Files.walk(tam[0])) {
				for (Path t : ds.sorted(Comparator.reverseOrder()).toList()) Files.delete(t);
			} catch (IOException e) {
				kiem("don thu muc tam", false, e);
			}
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		});
	}

	/** Người vắng: nợ phải còn nguyên trong sổ. */
	private static void kiemNo(UUID u) {
		Long n = BanCo.so.no.get(u);
		kiem("no: nguoi vang duoc ghi so", n != null && n == 10, n);
	}
}
