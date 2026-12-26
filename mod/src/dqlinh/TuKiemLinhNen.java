package dqlinh;

import com.mojang.authlib.GameProfile;
import dqboss.BossApi;
import dqchung.CongTac;
import dqchung.HeSoMoi;
import dqchung.HoSo;
import dqchung.TreoMay;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm lát Nền và hồn, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-linh-nen, kết quả ở log, dòng [Thu]. */
final class TuKiemLinhNen {
	private static final Logger LOG = LoggerFactory.getLogger("dqlinh");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "LinhNenThu";
	private static final String[] NGUON = {"thu.linh.a", "thu.linh.b"};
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

	private TuKiemLinhNen() {}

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
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-linh-nen")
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
		LOG.info("[Thu] {} linh-nen: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	private static void goiVao(MinecraftServer s, BlockPos san) {
		lenhMc(s, "player " + TEN + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
	}

	private static boolean bang(double a, double b) {
		return Math.abs(a - b) <= 1e-6;
	}

	private static Mob quai(ServerLevel w, BlockPos o) {
		Mob m = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
		m.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
		m.setNoAi(true);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		m.setHealth(1000);
		w.addFreshEntity(m);
		QUAI.add(m);
		return m;
	}

	/** Một đòn kết liễu thật: MCEndgame tính từ ATTACK_DAMAGE gốc của người đánh. */
	private static void ket(Mob m, ServerPlayer p) {
		var st = p.getAttribute(Attributes.ATTACK_DAMAGE);
		double cu = st.getBaseValue();
		st.setBaseValue(10_000);
		m.damageCooldownTime = 0;
		m.hurtServer((ServerLevel) m.level(), p.damageSources().playerAttack(p), 10_000);
		st.setBaseValue(cu);
	}

	private static void xoaDiem(ServerPlayer p) {
		for (LoaiLinh l : LoaiLinh.values()) {
			Hon.dat(p, l, 0);
			HoSo.ghiSo(p, "linh.thuc." + l.ma, 0);
		}
		Hon.quen(p.getUUID());
	}

	private static ItemStack dau(net.minecraft.world.item.Item mon, String ma) {
		ItemStack s = new ItemStack(mon);
		CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putString("dq_boss", ma));
		return s;
	}

	private static Object tinh(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f.get(null);
	}

	private static void xoaHoSo(ServerPlayer p) throws Exception {
		((AttachmentTarget) p).removeAttached((AttachmentType<?>) tinh(HoSo.class, "LOAI"));
	}

	private static String chuoi(ServerPlayer p) {
		StringBuilder t = new StringBuilder();
		for (LoaiLinh l : LoaiLinh.values()) if (Hon.diem(p, l) != 0) t.append(l.ma).append('=').append(Hon.diem(p, l)).append(' ');
		return t.toString().strip();
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() + 6, 200, sinh.getZ() + 6);
		Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		FakePlayer ban = FakePlayer.get(w, new GameProfile(UUID.randomUUID(), "LinhNenBan"));
		boolean[] cu = new boolean[3];
		UUID[] id = new UUID[1];
		CU.clear();
		QUAI.clear();

		DON.add(buoc(() -> {
			for (String n : NGUON) HeSoMoi.go(n);
			QUAI.forEach(Entity::discard);
			QUAI.clear();
			CU.forEach((p, st) -> w.setBlock(p, st, 18));
			CU.clear();
			CongTac.dat("linh", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
			CongTac.dat("linh.satthuong", cu[1]);
			CongTac.dat("linh.chieu", cu[2]);
			CongTac.dat("linh", cu[0]);
			CauHinh.doc(DqLinh.tepCauHinh());
			TreoMay.ep(ban.getUUID(), null);
			Hon.quen(ban.getUUID());
			xoaHoSo(ban);
			ban.getInventory().clearContent();
			ServerPlayer p = ai.get();
			if (p == null) return;
			id[0] = p.getUUID();
			TreoMay.ep(id[0], null);
			Hon.quen(id[0]);
			p.setGameMode(GameType.SURVIVAL);
			p.getInventory().clearContent();
			xoaHoSo(p);
			lenhMc(s, "player " + TEN + " kill");
		}));
		DON.add(doi("nguoi gia ra", 200, () -> ai.get() == null));
		DON.add(buoc(() -> {
			if (id[0] != null) {
				((Map<?, ?>) tinh(HoSo.class, "BANG")).remove(id[0]);
				Path goc = s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so");
				Files.deleteIfExists(goc.resolve("xuat/" + id[0] + ".json"));
				Files.deleteIfExists(goc.resolve("ban-sao/" + id[0] + ".json"));
				Path truoc = goc.resolve("ban-sao/truoc-nhap");
				if (Files.isDirectory(truoc)) {
					try (var ds = Files.newDirectoryStream(truoc, id[0] + "-*.json")) {
						for (Path f : ds) Files.delete(f);
					}
				}
			}
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			cu[0] = CongTac.bat("linh");
			CongTac.dat("linh", true);
			cu[1] = CongTac.bat("linh.satthuong");
			cu[2] = CongTac.bat("linh.chieu");
			CauHinh.doc(Path.of("khong-co-tep-nay")); // số mặc định

			Method macDinh = CongTac.class.getDeclaredMethod("macDinh", String.class);
			macDinh.setAccessible(true);
			List<String> khoa = List.of("linh", "linh.satthuong", "linh.chieu");
			boolean tat = true;
			for (String k : khoa) tat &= !(boolean) macDinh.invoke(null, k);
			kiem("ba khoa tat san", tat && ((List<?>) tinh(CongTac.class, "KHOA")).containsAll(khoa), khoa);
			goiVao(s, san);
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
			TreoMay.ep(ban.getUUID(), false);
			xoaDiem(p);
		});

		// nhận loại
		lam(() -> {
			ServerPlayer p = ai.get();
			List<String> sai = new ArrayList<>();
			int n = 0;
			for (LoaiLinh l : LoaiLinh.values()) {
				if (!l.huyenThoai()) continue;
				n++;
				LoaiLinh ra = MonLinh.loai(BossApi.monHuyenThoai(l.ma, w.registryAccess()));
				if (ra != l) sai.add(l.ma + "->" + ra);
			}
			kiem("12 mon ra dung 12 loai", n == 12 && sai.isEmpty(), n + " mon, sai " + sai);
			LoaiLinh a = MonLinh.loai(dau(Items.IRON_SWORD, "thu")), b = MonLinh.loai(dau(Items.SHIELD, "thu")),
				c = MonLinh.loai(new ItemStack(Items.BOW)), d = MonLinh.loai(new ItemStack(Items.IRON_CHESTPLATE)), e = MonLinh.loai(new ItemStack(Items.STICK));
			kiem("dau la ra loai thuong", a == LoaiLinh.THUONG_GAN && b == LoaiLinh.THUONG_GIAP && c == LoaiLinh.THUONG_XA && d == LoaiLinh.THUONG_GIAP && e == null,
				a + " " + b + " " + c + " " + d + " " + e);
			DamageSource danh = w.damageSources().playerAttack(p);
			kiem("tay khong ra null", MonLinh.loai(ItemStack.EMPTY) == null && MonLinh.vuKhi(p, danh).isEmpty() && MonLinh.dangMang(p, danh).isEmpty(), MonLinh.dangMang(p, danh));
		});

		// cấp, trần cấp, trần phút
		lam(() -> {
			ServerPlayer p = ai.get();
			LoaiLinh l = LoaiLinh.THO_MO;
			int[] diem = {59, 60, 3299, 3300}, muon = {0, 1, 9, 10};
			List<Integer> ra = new ArrayList<>();
			boolean dung = true;
			for (int i = 0; i < diem.length; i++) {
				Hon.dat(p, l, diem[i]);
				ra.add(Hon.cap(p, l));
				dung &= Hon.cap(p, l) == muon[i];
			}
			kiem("nguong cap: 59, 60, 3299, 3300", dung, ra);

			xoaDiem(p);
			Hon.cong(p, l, 100_000, true);
			int chua = Hon.cap(p, l);
			double dChua = Hon.diem(p, l);
			HoSo.ghiSo(p, "linh.thuc." + l.ma, 1);
			Hon.cong(p, l, 100_000, true);
			int da = Hon.cap(p, l);
			HoSo.ghiSo(p, "linh.thuc.thuong_gan", 1);
			Hon.cong(p, LoaiLinh.THUONG_GAN, 100_000, true);
			int thuong = Hon.cap(p, LoaiLinh.THUONG_GAN);
			kiem("chua thuc dung o 10, da thuc dung o 20, thuong dung o 10", chua == 10 && bang(dChua, 3300) && da == 20 && bang(Hon.diem(p, l), 12600) && thuong == 10
				&& bang(Hon.diem(p, LoaiLinh.THUONG_GAN), 3300), chua + " " + da + " " + thuong + ", " + chuoi(p));

			xoaDiem(p);
			double a = Hon.cong(p, LoaiLinh.PHARAOH, 100, false), b = Hon.cong(p, LoaiLinh.PHARAOH, 5, false), c = Hon.cong(p, LoaiLinh.PHARAOH, 400, true),
				d = Hon.cong(p, LoaiLinh.HU_KHONG, 100, false);
			kiem("tran 45 diem moi phut; boss 400 vao du", bang(a, 45) && bang(b, 0) && bang(c, 400) && bang(d, 45), a + " " + b + " " + c + " " + d);

			xoaDiem(p);
			TreoMay.ep(p.getUUID(), true);
			double treo = Hon.cong(p, LoaiLinh.PHARAOH, 400, true);
			TreoMay.ep(p.getUUID(), false);
			p.setGameMode(GameType.CREATIVE);
			double tao = Hon.cong(p, LoaiLinh.PHARAOH, 400, true);
			p.setGameMode(GameType.SURVIVAL);
			kiem("treo may, sang tao: 0", treo == 0 && tao == 0 && Hon.diem(p, LoaiLinh.PHARAOH) == 0, treo + " " + tao);
		});

		// cho mượn
		lam(() -> {
			ServerPlayer p = ai.get();
			xoaDiem(p);
			Hon.dat(p, LoaiLinh.PHARAOH, 3300);
			ban.setItemInHand(InteractionHand.MAIN_HAND, BossApi.monHuyenThoai("pharaoh", w.registryAccess()));
			LoaiLinh l = MonLinh.loai(ban.getMainHandItem());
			int truoc = Hon.cap(ban, l);
			Hon.cong(ban, l, 60, true);
			kiem("cho muon: nguoi cam doc hon cua chinh minh", l == LoaiLinh.PHARAOH && truoc == 0 && Hon.cap(ban, l) == 1 && bang(Hon.diem(p, l), 3300),
				l + " " + truoc + " " + Hon.cap(ban, l) + " " + Hon.diem(p, l));
		});

		// điểm đánh quái, đòn thật
		lam(() -> {
			ServerPlayer p = ai.get();
			p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
			p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
			String[] the = {null, "dqquai.hang.tinhnhue", "quantri.spawner", "dqboss"};
			String[] ten = {"ha quai thuong: 5, moi loai mot lan", "ha quai tinh nhue: 25", "quai long: x0,1", "boss nha khong tinh diem quai"};
			double[] muon = {5, 25, 0.5, 0};
			for (int i = 0; i < the.length; i++) {
				xoaDiem(p);
				Mob m = quai(w, san.offset(2, 1, 0));
				for (String t : List.copyOf(m.entityTags())) if (t.startsWith("dqquai.hang.")) m.removeTag(t);
				if (the[i] != null) m.addTag(the[i]);
				ket(m, p);
				double gan = Hon.diem(p, LoaiLinh.THUONG_GAN), giap = Hon.diem(p, LoaiLinh.THUONG_GIAP);
				kiem(ten[i], !m.isAlive() && bang(gan, muon[i]) && bang(giap, muon[i]), chuoi(p));
				m.discard();
			}
			xoaDiem(p);
			CongTac.dat("linh", false);
			Mob m = quai(w, san.offset(2, 1, 0));
			ket(m, p);
			DqLinh.haBoss(s, Set.of(p.getUUID()));
			kiem("tat linh: ha quai va boss khong co diem", !m.isAlive() && chuoi(p).isEmpty(), chuoi(p));
			CongTac.dat("linh", true);

			xoaDiem(p);
			Hon.cong(p, LoaiLinh.THUONG_GAN, 45, false);
			DqLinh.haBoss(s, Set.of(p.getUUID()));
			kiem("ha boss: moi loai dang mang +400, khong bi tran phut", bang(Hon.diem(p, LoaiLinh.THUONG_GAN), 445) && bang(Hon.diem(p, LoaiLinh.THUONG_GIAP), 400), chuoi(p));
			p.getInventory().clearContent();
			p.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
			p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		});

		// HeSoMoi
		lam(() -> {
			ServerPlayer p = ai.get();
			Mob m = quai(w, san.offset(3, 1, 0));
			DamageSource danh = w.damageSources().playerAttack(p);
			DamageSource[] thay = new DamageSource[1];
			double nen = HeSoMoi.gay(p, m);
			HeSoMoi.dangKyGayNguon(NGUON[0], 0.1, (x, y, nguon) -> {
				thay[0] = nguon;
				return nguon == null ? 0.01 : 0.02;
			});
			HeSoMoi.dangKyGay(NGUON[1], 0.1, (x, y) -> 0.03);
			double khong = HeSoMoi.gay(p, m) - nen;
			boolean rong = thay[0] == null;
			float ra = HeSoMoi.sauTru(m, danh, 10);
			boolean dung = thay[0] == danh;
			thay[0] = null;
			p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
			m.hurtServer(w, danh, 10);
			// MCEndgame thay đối tượng nguồn trên đường đi, nên so nội dung: người đánh, thực thể trực tiếp, vũ khí
			DamageSource toi = thay[0];
			boolean giu = toi != null && toi.getEntity() == p && toi.getDirectEntity() == p && toi.getWeaponItem() == p.getMainHandItem();
			kiem("dangKyGayNguon nhan dung nguon", dung && giu && bang(ra, (float) (10 * (1 + nen + 0.05))), ra + " " + (toi == null ? null : toi.getClass().getSimpleName()) + " " + giu);
			p.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
			kiem("dangKyGay cu khong doi", rong && bang(khong, 0.04), khong);
			for (String n : NGUON) HeSoMoi.go(n);
			m.discard();
		});

		// chết, hồi sinh, thoát, vào lại
		lam(() -> {
			ServerPlayer p = ai.get();
			xoaDiem(p);
			Hon.dat(p, LoaiLinh.PHARAOH, 1234.5);
			HoSo.ghiSo(p, "linh.thuc.pharaoh", 1);
			// cùng đường PlayerList.respawn của người chết thật
			ServerPlayer moi = s.getPlayerList().respawn(p, false, Entity.RemovalReason.KILLED);
			moi.connection.player = moi;
		});
		VIEC.add(i -> i >= 20);
		lam(() -> {
			ServerPlayer p = ai.get();
			kiem("chet, hoi sinh: diem con nguyen", bang(Hon.diem(p, LoaiLinh.PHARAOH), 1234.5) && Hon.daThuc(p, LoaiLinh.PHARAOH), chuoi(p));
			// sau hồi sinh không còn là người giả của Carpet nên gỡ thẳng; remove() vẫn ghi dữ liệu người chơi
			s.getPlayerList().remove(p);
		});
		VIEC.add(i -> i >= 20);
		lam(() -> goiVao(s, san));
		VIEC.add(doi("nguoi gia vao lai", 400, () -> ai.get() != null));
		VIEC.add(i -> i >= 20);
		lam(() -> {
			ServerPlayer p = ai.get();
			TreoMay.ep(p.getUUID(), false);
			kiem("thoat, vao lai: diem con nguyen", bang(Hon.diem(p, LoaiLinh.PHARAOH), 1234.5) && Hon.daThuc(p, LoaiLinh.PHARAOH), chuoi(p));

			lenhMc(s, "dq15-hoso xuat " + TEN);
			String truoc = chuoi(p);
			xoaDiem(p);
			lenhMc(s, "dq15-hoso nhap " + TEN);
			kiem("xuat roi nhap dq15-hoso: hon bang nhau", !truoc.isEmpty() && chuoi(p).equals(truoc) && Hon.daThuc(p, LoaiLinh.PHARAOH), truoc + " / " + chuoi(p));

			lenhMc(s, "dq15-linh dat " + TEN + " hu_khong 100");
			lenhMc(s, "dq15-linh xem " + TEN);
			kiem("lenh dq15-linh dat ghi dung diem", bang(Hon.diem(p, LoaiLinh.HU_KHONG), 100), chuoi(p));
		});
		lam(TuKiemLinhNen::cauHinh);
		lam(TuKiemLinhNen::sangDon);
	}

	private static boolean laMacDinh() {
		return CauHinh.bacDiem == 60 && CauHinh.tranPhut == 45 && CauHinh.heFarm == 0.1 && CauHinh.capThucI == 20 && CauHinh.gayMoiCap == 0.005
			&& CauHinh.diemBoss == 400 && CauHinh.diemViec.size() == 9 && CauHinh.diemViec.get("bang_vuong") == 30;
	}

	private static void cauHinh() throws IOException {
		Path tam = Files.createTempDirectory("dq-linh");
		Path tep = tam.resolve("dq-linh.json");
		try {
			CauHinh.doc(tep);
			boolean thieu = laMacDinh();
			Files.writeString(tep, "{\"bacDiem\":0,\"tranPhut\":\"nhieu\",\"heFarm\":2,\"diemViec\":{\"bang_vuong\":-1},\"diemBoss\":500}");
			CauHinh.doc(tep);
			boolean rieng = CauHinh.diemBoss == 500;
			CauHinh.diemBoss = 400;
			kiem("cau hinh: thieu tep, khoa hong ra mac dinh", thieu && rieng && laMacDinh(), thieu + " " + rieng + " " + CauHinh.bacDiem);
		} finally {
			Files.deleteIfExists(tep);
			Files.delete(tam);
			CauHinh.doc(Path.of("khong-co-tep-nay"));
		}
	}
}
