package dqlinh;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dqboss.BossApi;
import dqchung.CongTac;
import dqchung.DemMs;
import dqchung.Guc;
import dqchung.HeSoMoi;
import dqchung.HoSo;
import dqchung.LenhChoi;
import dqchung.Man;
import dqchung.ManHinh;
import dqchung.SuKien;
import dqchung.TreoMay;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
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
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tự kiểm trọn vòng qua đường người chơi (lệnh /linh, /chieu, nút của màn, hạ quái thật), chỉ có trên server thử (cần Carpet):
 * lệnh dq15-tukiem-linh, kết quả ở log, dòng [Thu].
 */
final class TuKiemLinh {
	private static final Logger LOG = LoggerFactory.getLogger("dqlinh");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "LinhTronVong";
	private static final String NGUON = "thu.linh.tron";
	private static final Set<String> LOAI = Set.of("the", "dong", "thanh", "muc");
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	private static final Map<BlockPos, BlockState> CU = new LinkedHashMap<>();
	private static final List<Entity> QUAI = new ArrayList<>();
	/** Dòng lệnh trả về của lệnh người chơi chạy gần nhất. */
	private static final List<String> NGHE = new ArrayList<>();
	private static int dem;
	private static int dat;
	private static int hong;
	private static int soMan;
	private static String manSai = "";
	/** Một bước tiền đề của nhánh đang chạy đã hỏng: bỏ các bước còn lại của nhánh. */
	private static boolean dut;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemLinh() {}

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
					dut = true;
				}
				if (!xong) return;
				VIEC.poll();
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-linh")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				dem = 0;
				soMan = 0;
				manSai = "";
				dut = false;
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} linh: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	/** Câu tiền đề: hỏng thì ngắt nhánh. */
	private static boolean phai(String ten, boolean ok, Object thay) {
		kiem(ten, ok, thay);
		if (!ok) dut = true;
		return ok;
	}

	private static void lam(Viec v) {
		VIEC.add(i -> {
			if (!dut) v.chay();
			return true;
		});
	}

	private static void cho(int tick) {
		VIEC.add(i -> dut || i >= tick);
	}

	private static void doi(String ten, int toiDa, BooleanSupplier x) {
		VIEC.add(i -> {
			if (dut || x.getAsBoolean()) return true;
			if (i < toiDa) return false;
			phai("qua han " + toiDa + " tick: " + ten, false, i);
			return true;
		});
	}

	private static void lenhMc(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}

	/** Người chơi gõ lệnh. */
	private static void go(ServerPlayer p, String lenh) {
		NGHE.clear();
		CommandSource nghe = new CommandSource() {
			@Override
			public void sendSystemMessage(Component c) {
				NGHE.add(c.getString());
			}

			@Override
			public boolean acceptsSuccess() {
				return true;
			}

			@Override
			public boolean acceptsFailure() {
				return true;
			}

			@Override
			public boolean shouldInformAdmins() {
				return false;
			}
		};
		p.level().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withSource(nghe), lenh);
	}

	/** Màn phím G (dựng bằng hàm của dqduan, gọi phản chiếu) có nút id "linh" không. */
	private static boolean coNutLinh(ServerPlayer p) throws Exception {
		Method m = Class.forName("dqduan.Viec").getDeclaredMethod("man", ServerPlayer.class);
		m.setAccessible(true);
		for (JsonElement n : JsonParser.parseString(((Man) m.invoke(null, p)).json()).getAsJsonObject().getAsJsonArray("nut")) {
			if (n.getAsJsonObject().get("id").getAsString().equals("linh")) return true;
		}
		return false;
	}

	/** Soát màn vừa dựng: chỉ bốn loại khối, dưới 30.000 byte. */
	private static String man() {
		String json = ManLinh.jsonCuoi;
		soMan++;
		if (json.getBytes(StandardCharsets.UTF_8).length >= 30_000) manSai = "dai " + json.length();
		for (JsonElement k : JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("khoi")) {
			String loai = k.getAsJsonObject().get("loai").getAsString();
			if (!LOAI.contains(loai)) manSai = "loai " + loai;
		}
		return json;
	}

	private static Field truong(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f;
	}

	private static Mob quai(ServerLevel w, EntityType<? extends Mob> loai, double x, double y, double z) {
		Mob m = loai.create(w, EntitySpawnReason.COMMAND);
		m.snapTo(x, y, z, 180, 0);
		m.setNoAi(true);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		m.setHealth(1000);
		w.addFreshEntity(m);
		QUAI.add(m);
		return m;
	}

	/** Đồ và kinh nghiệm rơi ra trên sân thử: xoá ngay để người giả không nhặt. */
	private static void donRoi(ServerLevel w, BlockPos san) {
		AABB vung = new AABB(san).inflate(16, 8, 16);
		w.getEntitiesOfClass(ItemEntity.class, vung).forEach(Entity::discard);
		w.getEntitiesOfClass(ExperienceOrb.class, vung).forEach(Entity::discard);
	}

	/**
	 * Hạ thật một con xác sống cạnh người chơi; MCEndgame tính từ ATTACK_DAMAGE gốc của người đánh nên nâng gốc trong đúng một đòn.
	 * Trả true nếu con quái đã chết.
	 */
	private static boolean ha(ServerPlayer p, BlockPos san) {
		ServerLevel w = p.level();
		Mob m = quai(w, EntityTypes.ZOMBIE, san.getX() + 0.5, san.getY() + 1, san.getZ() - 2.5);
		var st = p.getAttribute(Attributes.ATTACK_DAMAGE);
		double cu = st.getBaseValue();
		st.setBaseValue(10_000);
		m.damageCooldownTime = 0;
		m.hurtServer(w, p.damageSources().playerAttack(p), 10_000);
		st.setBaseValue(cu);
		boolean chet = m.isDeadOrDying();
		m.discard();
		donRoi(w, san);
		return chet;
	}

	/** Phát sự kiện boss thật, tạm chỉ giữ hàm nghe của dqlinh để không đụng sổ của hệ khác. */
	private static void phatBoss(String ma, UUID ai) throws Exception {
		phatBoss((List<?>) truong(SuKien.class, "BOSS").get(null), ma, ai);
	}

	private static <T> void phatBoss(List<T> nghe, String ma, UUID ai) {
		List<T> cu = new ArrayList<>(nghe);
		try {
			nghe.removeIf(x -> !x.getClass().getName().startsWith("dqlinh."));
			if (nghe.isEmpty()) throw new IllegalStateException("dqlinh chua nghe su kien boss");
			SuKien.bossHa(ma, Set.of(ai), Set.of(), false);
		} finally {
			nghe.clear();
			nghe.addAll(cu);
		}
	}

	/** Số nano giây đồng hồ "linh" của DemMs đã cộng trong kỳ. */
	private static long nanoLinh() throws Exception {
		Object d = ((Map<?, ?>) truong(DemMs.class, "HE").get(null)).get("linh");
		return d == null ? -1 : truong(d.getClass(), "cong").getLong(d);
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() + 6, 200, sinh.getZ() + 6);
		Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		boolean[] cu = new boolean[3];
		boolean[] daLuu = new boolean[1];
		UUID[] id = new UUID[1];
		List<ItemStack> chep = new ArrayList<>();
		Mob[] bia = new Mob[1];
		long[] so = new long[1];
		CU.clear();
		QUAI.clear();

		lam(() -> {
			cu[0] = CongTac.bat("linh");
			CongTac.dat("linh", true);
			cu[1] = CongTac.bat("linh.satthuong");
			cu[2] = CongTac.bat("linh.chieu");
			daLuu[0] = true;
			CongTac.dat("linh.satthuong", false);
			CongTac.dat("linh.chieu", false);
			CongTac.dat("linh", false);
			CauHinh.doc(Path.of("khong-co-tep-nay")); // số mặc định
			lenhMc(s, "player " + TEN + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
		});
		doi("nguoi gia vao", 400, () -> ai.get() != null);
		lam(() -> {
			for (int x = -6; x <= 6; x++) {
				for (int z = -6; z <= 10; z++) {
					BlockPos o = san.offset(x, 0, z);
					CU.put(o, w.getBlockState(o));
					w.setBlock(o, Blocks.STONE.defaultBlockState(), 18);
				}
			}
			ServerPlayer p = ai.get();
			id[0] = p.getUUID();
			TreoMay.ep(id[0], false);
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			p.getInventory().clearContent();
			((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
			Hon.quen(id[0]);
			p.setItemInHand(InteractionHand.MAIN_HAND, BossApi.monHuyenThoai(LoaiLinh.PHARAOH.ma, w.registryAccess()));
			p.getInventory().setItem(9, BossApi.monHuyenThoai(LoaiLinh.THO_MO.ma, w.registryAccess()));
			p.getInventory().setItem(10, new ItemStack(Items.IRON_CHESTPLATE));
		});
		cho(40);
		lam(() -> {
			var tui = ai.get().getInventory();
			for (int i = 0; i < tui.getContainerSize(); i++) chep.add(tui.getItem(i).copy());
		});

		// ---- tắt, chưa có hồn, có hồn ----
		lam(() -> {
			ServerPlayer p = ai.get();
			Hon.dat(p, LoaiLinh.THUONG_GAN, 1);
			int truoc = ManLinh.lanMan;
			go(p, "linh");
			kiem("tat: /linh tra 'Khong co lenh nay.'", ManLinh.lanMan == truoc && NGHE.contains("Không có lệnh này.") && !LenhChoi.co("linh"), NGHE);
			kiem("tat: phim G khong co nut linh", !coNutLinh(p), "");
			Hon.dat(p, LoaiLinh.THUONG_GAN, 0);
			CongTac.dat("linh", true);
			kiem("bat, chua co diem hon: khong nut", !coNutLinh(p), "");
			Hon.dat(p, LoaiLinh.THUONG_GAN, 1);
			kiem("co diem: co nut", coNutLinh(p), "");
			truoc = ManLinh.lanMan;
			ManHinh.mo(p, "viec");
			go(p, "dq bam viec linh");
			kiem("nut Khi Linh o phim G mo man linh", ManLinh.lanMan == truoc + 1 && man().contains("\"linh\""), ManLinh.lanMan - truoc);
			Hon.dat(p, LoaiLinh.THUONG_GAN, 0);
		});
		cho(25);

		// ---- trọn vòng: hạ quái, lên cấp, Thức I, đeo, dùng chiêu ----
		lam(() -> {
			Hon.quen(id[0]);
			Hon.lenCapCuoi = "";
			Hon.soNhac = 0;
			// cấu hình thử cho nhanh: bậc điểm nhỏ, nới trần phút
			CauHinh.bacDiem = 1;
			CauHinh.tranPhut = 1000;
		});
		VIEC.add(i -> {
			if (dut) return true;
			ServerPlayer p = ai.get();
			int cap = Hon.cap(p, LoaiLinh.PHARAOH);
			if (cap >= CauHinh.capChuaThuc) return true;
			if (i >= 40) return !phai("ha 40 con ma hon chua toi cap Thuc I", false, cap);
			// câu tiền đề lặp lại, chỉ in khi hỏng
			if (!ha(p, san)) return !phai("ha quai that", false, "lan " + i);
			int sau = Hon.cap(p, LoaiLinh.PHARAOH);
			if (sau > cap && !Hon.lenCapCuoi.equals("Hồn Kiếm Mặt Trời lên cấp " + sau)) phai("dong len cap", false, Hon.lenCapCuoi);
			return false;
		});
		lam(() -> {
			ServerPlayer p = ai.get();
			kiem("ha quai toi khi hon len cap", Hon.cap(p, LoaiLinh.PHARAOH) == CauHinh.capChuaThuc && Hon.diem(p, LoaiLinh.PHARAOH) > 0, Hon.diem(p, LoaiLinh.PHARAOH));
			kiem("len cap co dong thanh hanh dong", Hon.lenCapCuoi.equals("Hồn Kiếm Mặt Trời lên cấp " + CauHinh.capChuaThuc), Hon.lenCapCuoi);
			ha(p, san);
			kiem("toi cap 10 co tin nhac mot lan", Hon.soNhac == 1, Hon.soNhac);
			HoSo.congTanTinh(p, 100, "thu");
			go(p, "linh");
			String m = man();
			phai("/linh mo man co nut Thuc I", m.contains("thuc:pharaoh") && m.contains("Thức I, 150 Tàn Tinh") && m.contains("Tàn Tinh: 100") && m.contains("Chưa có hồn:"), m);
			ManLinh.loiCuoi = "";
			go(p, "dq bam linh thuc:pharaoh");
			man();
			kiem("thieu Tan Tinh: bao thieu, khong tru", !Hon.daThuc(p, LoaiLinh.PHARAOH) && HoSo.tanTinh(p) == 100 && ManLinh.loiCuoi.equals("Cần 150 Tàn Tinh, bạn có 100."),
				ManLinh.loiCuoi + " / " + HoSo.tanTinh(p));
		});
		cho(25);
		lam(() -> {
			ServerPlayer p = ai.get();
			HoSo.congTanTinh(p, 200, "thu");
			go(p, "linh");
			go(p, "dq bam linh thuc:pharaoh");
			String m = man();
			kiem("chieu dang tat: man khong moi deo chieu", !m.contains("deo:pharaoh") && m.contains("Chiêu chưa mở"), m.contains("deo:"));
			CongTac.dat("linh.chieu", true);
			go(p, "linh");
			m = man();
			phai("nut Thuc I mo duoc, tru dung 150", Hon.daThuc(p, LoaiLinh.PHARAOH) && HoSo.tanTinh(p) == 150 && m.contains("deo:pharaoh"), HoSo.tanTinh(p));
			go(p, "dq bam linh thuc:pharaoh");
			kiem("nut Thuc I cu sau khi da thuc: tu choi, khong tru them", HoSo.tanTinh(p) == 150, HoSo.tanTinh(p));
			go(p, "dq bam linh deo:pharaoh");
			m = man();
			phai("nut Deo chieu", HoSo.docChu(p, "linh.chon").equals("pharaoh") && m.contains("Đang đeo"), HoSo.docChu(p, "linh.chon"));
			CongTac.dat("linh.chieu", false);
		});
		cho(25);
		lam(() -> {
			// nút còn trên màn nhưng trạng thái đã đổi: hàm xử lý phải tự từ chối
			ServerPlayer p = ai.get();
			Hon.dat(p, LoaiLinh.THO_MO, Hon.tong(CauHinh.capChuaThuc));
			go(p, "linh");
			boolean coNut = man().contains("thuc:tho_mo");
			boolean mo = ThucTinh.mo(p, LoaiLinh.THO_MO);
			long con = HoSo.tanTinh(p);
			HoSo.congTanTinh(p, 200, "thu");
			ManLinh.loiCuoi = "";
			go(p, "dq bam linh thuc:tho_mo");
			kiem("trang thai da doi: nut cu bi tu choi, khong tru", coNut && mo && con == 0 && HoSo.tanTinh(p) == 200 && ManLinh.loiCuoi.contains("đã thức rồi"),
				coNut + " " + mo + " " + HoSo.tanTinh(p) + " " + ManLinh.loiCuoi);
		});
		cho(25);
		lam(() -> {
			ServerPlayer p = ai.get();
			CongTac.dat("linh.chieu", true);
			Chieu.HOI.remove(id[0]);
			p.setYRot(0);
			p.setXRot(0);
			p.setYHeadRot(0);
			bia[0] = quai(w, EntityTypes.HUSK, san.getX() + 0.5, san.getY() + 1, san.getZ() + 4.5);
			bia[0].damageCooldownTime = 0;
			bia[0].hurtServer(w, p.damageSources().playerAttack(p), 1); // đang giao chiến
		});
		cho(15);
		lam(() -> {
			ServerPlayer p = ai.get();
			float truoc = bia[0].getHealth();
			Chieu.loiCuoi = "";
			go(p, "chieu");
			float sau = bia[0].getHealth();
			phai("/chieu giua giao chien co tac dung", sau < truoc && Chieu.conHoi(p) > 0, truoc + " -> " + sau + " " + Chieu.loiCuoi);
			go(p, "chieu");
			kiem("bam lan nua: bao con hoi", Chieu.loiCuoi.startsWith("Chiêu còn ") && bia[0].getHealth() == sau, Chieu.loiCuoi);
		});
		lam(() -> {
			QUAI.forEach(Entity::discard);
			donRoi(w, san);
		});

		// ---- gục, boss, trần chung, đồng hồ ----
		VIEC.add(i -> {
			dut = ai.get() == null || id[0] == null;
			CauHinh.doc(Path.of("khong-co-tep-nay"));
			return true;
		});
		lam(() -> {
			ServerPlayer p = ai.get();
			Hon.quen(id[0]);
			double truoc = Hon.diem(p, LoaiLinh.PHARAOH);
			boolean guc = Guc.ep(p, true);
			boolean chet = ha(p, san);
			double giua = Hon.diem(p, LoaiLinh.PHARAOH);
			boolean day = Guc.ep(p, false);
			boolean chet2 = ha(p, san);
			double sau = Hon.diem(p, LoaiLinh.PHARAOH);
			kiem("guc: ha quai khong co diem", guc && day && chet && chet2 && giua == truoc && sau > giua, truoc + " " + giua + " " + sau + " " + chet);
		});
		lam(() -> {
			ServerPlayer p = ai.get();
			double truoc = Hon.diem(p, LoaiLinh.PHARAOH);
			phatBoss("moc_tinh", id[0]);
			double sau = Hon.diem(p, LoaiLinh.PHARAOH);
			kiem("ha boss qua su kien: +400 cho loai dang mang", Math.abs(sau - truoc - 400) < 1e-9, truoc + " -> " + sau);
		});
		lam(() -> {
			ServerPlayer p = ai.get();
			Hon.dat(p, LoaiLinh.PHARAOH, Hon.tong(CauHinh.capThucI));
			CongTac.dat("linh.satthuong", true);
			Mob m = quai(w, EntityTypes.HUSK, san.getX() + 0.5, san.getY() + 1, san.getZ() + 3.5);
			var danh = p.damageSources().playerAttack(p);
			double rieng = SucLinh.gay(p, m, danh), tong;
			try {
				HeSoMoi.dangKyGay(NGUON, 1, (x, y) -> 0.45);
				tong = HeSoMoi.gay(p, m, danh);
			} finally {
				HeSoMoi.go(NGUON);
			}
			kiem("linh.satthuong cung nguon thu 0,45: tong gay khong qua 0,50", rieng > 0.05 && Math.abs(tong - 0.5) <= 1e-9, rieng + " " + tong);
			m.discard();
		});
		lam(() -> {
			truong(DemMs.class, "phutTruoc").setLong(null, Util.getMillis()); // hoãn kỳ chốt để số không bị đặt lại giữa chừng
			so[0] = nanoLinh();
		});
		cho(100);
		lam(() -> {
			long sau = nanoLinh();
			double ms = (sau - so[0]) / 1e6 / 100;
			kiem("DemMs he linh duoi 0,3 ms moi nhip luc yen", so[0] >= 0 && sau >= so[0] && ms < 0.3, ms);
		});
		lam(() -> {
			// màn đầy nhất: cả 15 loại có hồn, 12 huyền thoại đã thức
			ServerPlayer p = ai.get();
			for (LoaiLinh l : LoaiLinh.values()) {
				Hon.dat(p, l, 1_000_000);
				if (l.huyenThoai()) HoSo.ghiSo(p, "linh.thuc." + l.ma, 1);
			}
			go(p, "linh");
			String m = man();
			kiem("JSON chi co bon loai khoi, duoi 30000 byte", soMan > 1 && manSai.isEmpty() && m.contains("đã tới trần"),
				soMan + " man, " + m.getBytes(StandardCharsets.UTF_8).length + " byte " + manSai);
		});
		lam(() -> {
			var tui = ai.get().getInventory();
			List<String> sai = new ArrayList<>();
			int n = 0;
			for (int i = 0; i < chep.size(); i++) {
				if (!chep.get(i).isEmpty()) n++;
				// ô lúc chép rỗng cũng so: đồ dư sau bài phải bị bắt
				if (!ItemStack.matches(chep.get(i), tui.getItem(i))) sai.add(i + ":" + chep.get(i).getHoverName().getString() + " -> " + tui.getItem(i).getHoverName().getString());
			}
			kiem("sau tron bai, moi mon cua nguoi gia khop ban chep truoc khi thu", n > 0 && sai.isEmpty(), n + " mon, sai " + sai);
		});

		// ---- dọn: chạy cả khi nhánh trên đứt ----
		VIEC.add(i -> {
			dut = false;
			return true;
		});
		lam(() -> {
			HeSoMoi.go(NGUON);
			QUAI.forEach(Entity::discard);
			QUAI.clear();
			donRoi(w, san);
			CU.forEach((q, st) -> w.setBlock(q, st, 18));
			CU.clear();
			CauHinh.doc(DqLinh.tepCauHinh());
			if (daLuu[0]) {
				CongTac.dat("linh", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
				CongTac.dat("linh.satthuong", cu[1]);
				CongTac.dat("linh.chieu", cu[2]);
				CongTac.dat("linh", cu[0]);
			}
			ServerPlayer p = ai.get();
			if (p == null) return;
			Guc.ep(p, false);
			TreoMay.ep(p.getUUID(), null);
			Hon.quen(p.getUUID());
			Chieu.HOI.remove(p.getUUID());
			Chieu.GIAO_CHIEN.remove(p.getUUID());
			p.removeAllEffects();
			p.getInventory().clearContent();
			// xoá cả hồ sơ thử: điểm hồn, cờ thức, chiêu đeo, Tàn Tinh
			((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
			lenhMc(s, "player " + TEN + " kill");
		});
		doi("nguoi gia roi di", 200, () -> ai.get() == null);
		VIEC.add(i -> {
			dut = false;
			return true;
		});
		lam(() -> {
			if (id[0] != null) {
				((Map<?, ?>) truong(HoSo.class, "BANG").get(null)).remove(id[0]);
				Path goc = s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so");
				Files.deleteIfExists(goc.resolve("xuat/" + id[0] + ".json"));
				Files.deleteIfExists(goc.resolve("ban-sao/" + id[0] + ".json"));
			}
		});
		VIEC.add(i -> {
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
			return true;
		});
	}
}
