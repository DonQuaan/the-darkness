package dqlinh;

import com.mojang.authlib.GameProfile;
import dqboss.BossApi;
import dqchung.CongTac;
import dqchung.HeSoMoi;
import dqchung.HoSo;
import dqchung.TreoMay;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm lát Sức, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-linh-suc, kết quả ở log, dòng [Thu]. */
final class TuKiemLinhSuc {
	private static final Logger LOG = LoggerFactory.getLogger("dqlinh");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "LinhSucThu";
	private static final String NGUON = "thu.linh.suc";
	private static final int LAN = 40;
	/** Sai số tương đối khi so sát thương, nhỏ hơn hiệu ứng nhỏ nhất cần thấy (4 %). */
	private static final double SAI = 0.008;
	private static final EquipmentSlot[] GIAP = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	private static final Map<BlockPos, BlockState> CU = new LinkedHashMap<>();
	private static final List<Entity> QUAI = new ArrayList<>();
	private static boolean dangDon;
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

	private TuKiemLinhSuc() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			while (!VIEC.isEmpty()) {
				Buoc b = VIEC.peek();
				try {
					if (!b.chay(dem++)) return;
					if (VIEC.peek() == b) VIEC.poll(); // bước đã nhảy sang dọn thì hàng đã thay
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
					if (dangDon) VIEC.poll();
					else sangDon();
				}
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-linh-suc")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				dem = 0;
				dangDon = false;
				DON.clear();
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void sangDon() {
		dangDon = true;
		VIEC.clear();
		VIEC.addAll(DON);
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} linh-suc: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static Buoc buoc(Viec v) {
		return i -> {
			v.chay();
			return true;
		};
	}

	private static void lam(Viec v) {
		VIEC.add(buoc(v));
	}

	private static void cho(int tick) {
		VIEC.add(i -> i >= tick);
	}

	private static Buoc doi(String ten, int toiDa, BooleanSupplier x) {
		return i -> {
			if (x.getAsBoolean()) return true;
			if (i < toiDa) return false;
			kiem("qua han " + toiDa + " tick: " + ten, false, i);
			if (!dangDon) sangDon();
			return true;
		};
	}

	private static void lenhMc(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}

	/** Trung bình máu mất qua nhiều đòn; hồi đầy trước mỗi đòn. */
	private static double don(ServerLevel w, LivingEntity nan, DamageSource s) {
		double tong = 0;
		for (int i = 0; i < LAN; i++) {
			nan.setHealth(nan.getMaxHealth());
			nan.damageCooldownTime = 0;
			float truoc = nan.getHealth();
			nan.hurtServer(w, s, 8);
			tong += truoc - nan.getHealth();
		}
		nan.setHealth(nan.getMaxHealth());
		return tong / LAN;
	}

	/** Đòn gây khi bật linh.satthuong chia cho khi tắt, cùng một trang bị. */
	private static double tyGay(ServerLevel w, LivingEntity nan, DamageSource s) {
		CongTac.dat("linh.satthuong", false);
		double tat = don(w, nan, s);
		CongTac.dat("linh.satthuong", true);
		return don(w, nan, s) / tat;
	}

	/** Đòn chịu bị chia bao nhiêu: tắt chia cho bật. */
	private static double chia(ServerLevel w, ServerPlayer p, DamageSource s) {
		return 1 / tyGay(w, p, s);
	}

	private static boolean gan(double a, double b) {
		return Math.abs(a / b - 1) <= SAI;
	}

	private static String so(double... v) {
		StringBuilder t = new StringBuilder();
		for (double x : v) t.append(String.format(Locale.ROOT, "%.4f ", x));
		return t.toString().strip();
	}

	private static Mob quai(ServerLevel w, EntityType<? extends Mob> loai, BlockPos o) {
		Mob m = loai.create(w, EntitySpawnReason.COMMAND);
		m.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
		m.setNoAi(true);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		m.setHealth(1000);
		w.addFreshEntity(m);
		QUAI.add(m);
		return m;
	}

	/** Đặt một loại đúng ở cấp này; cấp trên trần chưa thức thì ghi cờ đã thức. */
	private static void datCap(ServerPlayer p, LoaiLinh l, int cap) {
		HoSo.ghiSo(p, "linh.thuc." + l.ma, cap > CauHinh.capChuaThuc && l.huyenThoai() ? 1 : 0);
		Hon.dat(p, l, Hon.tong(cap));
	}

	private static void xoaDiem(ServerPlayer p) {
		for (LoaiLinh l : LoaiLinh.values()) datCap(p, l, 0);
		Hon.quen(p.getUUID());
	}

	/** Mọi loại ở cấp cao nhất. */
	private static void dayDiem(ServerPlayer p) {
		for (LoaiLinh l : LoaiLinh.values()) datCap(p, l, l.huyenThoai() ? CauHinh.capThucI : CauHinh.capThuong);
	}

	private static String cat(Object o) {
		String s = String.valueOf(o);
		return s.length() > 400 ? s.substring(0, 400) + "..." : s;
	}

	private static double[] chiSo(ServerPlayer p) {
		return new double[] {p.getMaxHealth(), p.getAttributeValue(Attributes.ARMOR), p.getAttributeValue(Attributes.ARMOR_TOUGHNESS)};
	}

	/**
	 * Bắn một mũi tên bay thật bằng cung rồi đổi sang kiếm ngay, chờ tên trúng và ghi máu bia mất vào ra[o].
	 * Tên phải bay: MCEndgame nhân sát thương tên với vận tốc. Bia là husk để không cháy nắng trong lúc chờ.
	 */
	private static void banTen(ServerLevel w, Supplier<ServerPlayer> ai, BlockPos san, ItemStack cung, ItemStack kiem, boolean satThuong, int capCung, double[] ra, int o) {
		Mob[] bia = new Mob[1];
		lam(() -> {
			ServerPlayer p = ai.get();
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			xoaDiem(p);
			datCap(p, LoaiLinh.PHARAOH, 20);
			datCap(p, LoaiLinh.THUONG_XA, capCung);
			CongTac.dat("linh.satthuong", satThuong);
			bia[0] = quai(w, EntityTypes.HUSK, san.offset(-3, 1, 0));
			p.getInventory().setItem(10, ItemStack.EMPTY);
			p.setItemSlot(EquipmentSlot.MAINHAND, cung);
			Arrow m = new Arrow(w, p, new ItemStack(Items.ARROW), cung);
			m.shoot(bia[0].getX() - m.getX(), bia[0].getY(0.5) - m.getY(), bia[0].getZ() - m.getZ(), 3, 0);
			w.addFreshEntity(m);
			QUAI.add(m);
			p.setItemSlot(EquipmentSlot.MAINHAND, kiem);
			p.getInventory().setItem(10, cung);
		});
		VIEC.add(doi("mui ten trung bia " + o, 40, () -> bia[0].getHealth() < bia[0].getMaxHealth()));
		lam(() -> {
			ra[o] = bia[0].getMaxHealth() - bia[0].getHealth();
			bia[0].discard();
		});
	}

	private static Object tinh(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f.get(null);
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() + 6, 200, sinh.getZ() + 6);
		Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		boolean[] cu = new boolean[4];
		UUID[] id = new UUID[1];
		ItemStack kiemHt = BossApi.monHuyenThoai("pharaoh", w.registryAccess());
		ItemStack khien = BossApi.monHuyenThoai("thach_ve", w.registryAccess());
		ItemStack cung = new ItemStack(Items.BOW);
		ItemStack[] giap = {BossApi.monHuyenThoai("tuong_quan", w.registryAccess()), BossApi.monHuyenThoai("diem_vuong", w.registryAccess()),
			BossApi.monHuyenThoai("heo_vuong", w.registryAccess()), BossApi.monHuyenThoai("bang_vuong", w.registryAccess())};
		List<ItemStack> mon = new ArrayList<>(List.of(kiemHt, khien, cung));
		mon.addAll(List.of(giap));
		List<ItemStack> chep = new ArrayList<>();
		Mob[] bia = new Mob[2]; // con bị đánh, con đánh người
		double[][] nen = new double[1][];
		CU.clear();
		QUAI.clear();

		DON.add(buoc(() -> {
			HeSoMoi.go(NGUON);
			QUAI.forEach(Entity::discard);
			QUAI.clear();
			CU.forEach((p, st) -> w.setBlock(p, st, 18));
			CU.clear();
			CongTac.dat("linh", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
			CongTac.dat("linh.satthuong", cu[1]);
			CongTac.dat("linh.chieu", cu[2]);
			CongTac.dat("linh", cu[0]);
			CongTac.dat("khu", cu[3]);
			CauHinh.doc(DqLinh.tepCauHinh());
			ServerPlayer p = ai.get();
			if (p == null) return;
			id[0] = p.getUUID();
			SucLinh.xoaChieuGay(id[0]);
			TreoMay.ep(id[0], null);
			Hon.quen(id[0]);
			p.getInventory().clearContent();
			for (EquipmentSlot o : EquipmentSlot.values()) p.setItemSlot(o, ItemStack.EMPTY);
			((AttachmentTarget) p).removeAttached((AttachmentType<?>) tinh(HoSo.class, "LOAI"));
			lenhMc(s, "player " + TEN + " kill");
		}));
		DON.add(doi("nguoi gia ra", 200, () -> ai.get() == null));
		DON.add(buoc(() -> {
			if (id[0] != null) ((Map<?, ?>) tinh(HoSo.class, "BANG")).remove(id[0]);
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			cu[0] = CongTac.bat("linh");
			CongTac.dat("linh", true);
			cu[1] = CongTac.bat("linh.satthuong");
			cu[2] = CongTac.bat("linh.chieu");
			cu[3] = CongTac.bat("khu");
			CongTac.dat("khu", false); // không để phúc, Đèn thật chen vào phép đo
			CongTac.dat("linh", false);
			CauHinh.doc(Path.of("khong-co-tep-nay")); // số mặc định
			CauHinh.tranPhut = 0; // đòn thử không được tự cộng điểm hồn
			lenhMc(s, "player " + TEN + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> ai.get() != null));
		lam(() -> {
			for (int x = -5; x <= 5; x++) {
				for (int z = -5; z <= 5; z++) {
					BlockPos o = san.offset(x, 0, z);
					CU.put(o, w.getBlockState(o));
					w.setBlock(o, Blocks.STONE.defaultBlockState(), 18);
				}
			}
			ServerPlayer p = ai.get();
			id[0] = p.getUUID();
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			p.getInventory().clearContent();
			TreoMay.ep(id[0], false);
			xoaDiem(p);
			for (ItemStack m : mon) m.set(DataComponents.UNBREAKABLE, Unit.INSTANCE); // đòn thử không làm mòn đồ
			p.setItemSlot(EquipmentSlot.MAINHAND, kiemHt);
			p.setItemSlot(EquipmentSlot.OFFHAND, khien);
			for (int i = 0; i < GIAP.length; i++) p.setItemSlot(GIAP[i], giap[i]);
			p.getInventory().setItem(10, cung);
			bia[0] = quai(w, EntityTypes.ZOMBIE, san.offset(3, 1, 0));
			bia[1] = quai(w, EntityTypes.ZOMBIE, san.offset(0, 1, 3));
		});
		cho(105); // hết thời gian được che lúc mới vào; bộ chuẩn hoá đồ quét túi mỗi 100 nhịp và ghi dòng giáp lên giáp huyền thoại, chờ qua một lượt rồi mới chép

		// tắt: bằng nền
		lam(() -> {
			ServerPlayer p = ai.get();
			for (ItemStack m : mon) chep.add(m.copy());
			nen[0] = chiSo(p);
			DamageSource danh = w.damageSources().playerAttack(p), bi = w.damageSources().mobAttack(bia[1]);
			CongTac.dat("linh", true);
			CongTac.dat("linh.chieu", false);
			CongTac.dat("linh.satthuong", false);
			xoaDiem(p);
			double g = don(w, bia[0], danh), c = don(w, p, bi);
			kiem("don nen co sat thuong", g > 0 && c > 0, so(g, c));
			dayDiem(p);
			double a = don(w, bia[0], danh), b = don(w, p, bi);
			kiem("tat linh.satthuong ma linh bat: don bang nen", gan(a, g) && gan(b, c), so(a / g, b / c));
			CongTac.dat("linh.satthuong", true);
			CongTac.dat("linh", false);
			double d = don(w, bia[0], danh), e = don(w, p, bi);
			kiem("tat: don gay va chiu bang nen", gan(d, g) && gan(e, c), so(d / g, e / c));
			CongTac.dat("linh", true);
		});

		// đòn gây
		lam(() -> {
			ServerPlayer p = ai.get();
			DamageSource danh = w.damageSources().playerAttack(p);
			xoaDiem(p);
			datCap(p, LoaiLinh.PHARAOH, 10);
			double a = tyGay(w, bia[0], danh);
			datCap(p, LoaiLinh.PHARAOH, 20);
			double b = tyGay(w, bia[0], danh);
			kiem("vu khi cap 10: x1,05; cap 20: x1,10", gan(a, 1.05) && gan(b, 1.10), so(a, b));
			CauHinh.gayMoiCap = 0.05;
			double c = tyGay(w, bia[0], danh);
			CauHinh.gayMoiCap = 0.005;
			kiem("ep gayMoiCap 0,05: van khong qua x1,15", gan(c, 1.15), so(c));

			FakePlayer ban = FakePlayer.get(w, new GameProfile(UUID.randomUUID(), "LinhSucBan"));
			double gay = HeSoMoi.gay(p, bia[0], danh);
			float v = HeSoMoi.sauTru(ban, danh, 10);
			kiem("nguoi danh nguoi khong doi", gay > 0 && v == 10, so(gay, v));
		});

		// mũi tên thật từ cung thường, đổi sang kiếm huyền thoại cấp 20 trước khi tên trúng
		double[] ten = new double[3];
		banTen(w, ai, san, cung, kiemHt, false, 0, ten, 0); // nền của cung thường
		banTen(w, ai, san, cung, kiemHt, true, 0, ten, 1);
		banTen(w, ai, san, cung, kiemHt, true, 10, ten, 2);
		lam(() -> kiem("ban cung thuong roi cam kiem huyen thoai: mui ten khong an he so cua kiem",
			ten[0] > 0 && gan(ten[1] / ten[0], 1) && gan(ten[2] / ten[0], 1.05), so(ten)));

		// đòn chịu
		lam(() -> {
			ServerPlayer p = ai.get();
			DamageSource bi = w.damageSources().mobAttack(bia[1]);
			xoaDiem(p);
			for (LoaiLinh l : new LoaiLinh[] {LoaiLinh.TUONG_QUAN, LoaiLinh.DIEM_VUONG, LoaiLinh.HEO_VUONG, LoaiLinh.BANG_VUONG}) datCap(p, l, 20);
			CauHinh.chiuMoiCap = 0.01;
			double a = chia(w, p, bi);
			CauHinh.chiuMoiCap = 0.002;
			kiem("4 giap cap 20: don chiu chia 1,12", gan(a, 1.12), so(a));

			datCap(p, LoaiLinh.PHARAOH, 20); // kiếm trên tay không phải giáp hay khiên
			for (int i = 0; i < GIAP.length; i++) {
				p.setItemSlot(GIAP[i], ItemStack.EMPTY);
				p.getInventory().setItem(11 + i, giap[i]);
			}
			double b = chia(w, p, bi);
			p.getInventory().setItem(11, ItemStack.EMPTY);
			p.setItemSlot(GIAP[0], giap[0]);
			double c = chia(w, p, bi);
			kiem("giap trong tui khong tinh, chi giap dang mac", gan(b, 1) && gan(c, 1.04), so(b, c));
			datCap(p, LoaiLinh.THACH_VE, 20);
			double d = chia(w, p, bi);
			kiem("khien dang cam co tinh", gan(d, 1.08), so(d));

			for (int i = 1; i < GIAP.length; i++) {
				p.getInventory().setItem(11 + i, ItemStack.EMPTY);
				p.setItemSlot(GIAP[i], giap[i]);
			}
			dayDiem(p);
			CongTac.dat("linh.satthuong", true);
		});
		cho(25);
		lam(() -> {
			double[] a = nen[0], b = chiSo(ai.get());
			kiem("mau toi da khong doi", a[0] == b[0] && a[1] == b[1] && a[2] == b[2], so(a) + " / " + so(b));
		});

		// phần cộng tạm của chiêu
		double[] goc = new double[1];
		lam(() -> {
			ServerPlayer p = ai.get();
			DamageSource danh = w.damageSources().playerAttack(p);
			xoaDiem(p);
			CongTac.dat("linh.satthuong", false);
			CongTac.dat("linh.chieu", true);
			goc[0] = don(w, bia[0], danh);
			SucLinh.chieuGay(p, 0.5, 100);
			double a = don(w, bia[0], danh) / goc[0];
			CongTac.dat("linh.chieu", false);
			double b = don(w, bia[0], danh) / goc[0];
			CongTac.dat("linh.chieu", true);
			kiem("chieuGay dat 0,5 van khong qua +5 %", gan(a, 1.05), so(a));
			kiem("tat linh.chieu: chieuGay khong co tac dung", gan(b, 1), so(b));
			SucLinh.chieuGay(p, 0.05, 20);
			double c = don(w, bia[0], danh) / goc[0];
			kiem("chieuGay dat 0,05: don tang", gan(c, 1.05), so(c));
		});
		cho(25);
		lam(() -> {
			ServerPlayer p = ai.get();
			double a = don(w, bia[0], w.damageSources().playerAttack(p)) / goc[0];
			kiem("chieuGay het han: don ve nen", gan(a, 1), so(a));
			SucLinh.xoaChieuGay(p.getUUID());
			CongTac.dat("linh.chieu", false);
		});

		// trần chung với hệ khác
		lam(() -> {
			ServerPlayer p = ai.get();
			DamageSource danh = w.damageSources().playerAttack(p);
			xoaDiem(p);
			datCap(p, LoaiLinh.PHARAOH, 20);
			CongTac.dat("linh.satthuong", false);
			double a = don(w, bia[0], danh);
			HeSoMoi.dangKyGay(NGUON, 1, (x, y) -> 0.45);
			CongTac.dat("linh.satthuong", true);
			double tong = HeSoMoi.gay(p, bia[0], danh), b = don(w, bia[0], danh) / a;
			HeSoMoi.go(NGUON);
			kiem("them nguon khac: tong gay khong qua 0,50", Math.abs(tong - 0.5) <= 1e-9 && gan(b, 1.5), so(tong, b));
		});

		lam(() -> {
			List<String> sai = new ArrayList<>();
			for (int i = 0; i < mon.size(); i++) {
				if (ItemStack.matches(mon.get(i), chep.get(i))) continue;
				StringBuilder lech = new StringBuilder(mon.get(i).getHoverName().getString());
				if (mon.get(i).getCount() != chep.get(i).getCount()) lech.append(" so luong ").append(mon.get(i).getCount()).append("<>").append(chep.get(i).getCount());
				for (var c : mon.get(i).getComponents()) {
					Object goc0 = chep.get(i).get(c.type());
					if (!java.util.Objects.equals(c.value(), goc0)) lech.append(" | ").append(c.type()).append(": ").append(cat(goc0)).append(" -> ").append(cat(c.value()));
				}
				sai.add(lech.toString());
			}
			kiem("sau tron bai, moi mon cua nguoi gia khop ban chep truoc khi thu", chep.size() == mon.size() && sai.isEmpty(), chep.size() + " mon, sai " + sai);
		});
		lam(TuKiemLinhSuc::sangDon);
	}
}
