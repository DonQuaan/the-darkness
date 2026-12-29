package dqcuudao;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dqchung.CongTac;
import dqchung.DemMs;
import dqchung.DungMay;
import dqchung.HeSoMoi;
import dqchung.HoSo;
import dqchung.KinhNghiem;
import dqchung.LenhChoi;
import dqchung.ManHinh;
import dqchung.TreoMay;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tự kiểm trọn vòng của Cửu Đạo theo đúng đường người chơi, chỉ có trên server thử (cần Carpet):
 * lệnh dq15-tukiem-cuudao, kết quả ở log, dòng [Thu].
 */
final class TuKiemCuuDao {
	private static final Logger LOG = LoggerFactory.getLogger("dqcuudao");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "ThuDaoTron";
	private static final List<String> KHOA = List.of("cuudao", "cuudao.suc", "cuudao.kiep", "cuudao.chany");
	private static final List<String> TRANG = List.of("chinh", "kiep", "vo", "huyet0", "huyet1", "huyet2", "chinhdao", "nhom", "cach");
	private static final String[] RAC = {"", " ", "x", "mo", "mo:", "mo:zzz", "mo:chinh:x", "h", "h:", "h:0", "h:0:0", "h:0:4", "h:9:1", "h:-1:1", "h:a:b",
		"h:0:1:x", "chinh", "chinh:", "chinh:zzz", "chinh:satphat", "vo", "vo:", "van:x", "dotpha:x", "khaimo", "van", "dotpha", "..", "|||", "h:00:1"};
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	private static boolean dangDon;
	private static int dem, dat, hong;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemCuuDao() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			while (!VIEC.isEmpty()) {
				Buoc b = VIEC.peek();
				try {
					if (!b.chay(dem++)) return;
					if (VIEC.peek() == b) VIEC.poll();
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
					if (dangDon) VIEC.poll();
					else sangDon();
				}
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-cuudao")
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
		LOG.info("[Thu] {} cuudao: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	private static Field truong(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f;
	}

	private static boolean gan(double a, double b) {
		return Math.abs(a - b) < 1e-6;
	}

	/** Mọi khoá "cuudao*" trong hồ sơ, xếp theo tên; rỗng = chưa ghi gì. */
	private static String nhanh(ServerPlayer p) throws Exception {
		Object c = ((AttachmentTarget) p).getAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
		Map<String, String> ra = new TreeMap<>();
		if (c != null) loc((CompoundTag) c, ra);
		return ra.toString();
	}

	private static void loc(CompoundTag t, Map<String, String> ra) {
		for (String k : t.keySet()) {
			if (k.startsWith("cuudao")) ra.put(k, String.valueOf(t.get(k)));
			else t.getCompound(k).ifPresent(con -> loc(con, ra));
		}
	}

	private static int soModifier(LivingEntity e) {
		return (int) BuiltInRegistries.ATTRIBUTE.listElements().mapToLong(h -> {
			AttributeInstance a = e.getAttribute(h);
			return a == null ? 0 : a.getModifiers().stream().map(AttributeModifier::id)
				.filter(id -> id.getNamespace().equals("the-darkness") && id.getPath().startsWith("cuudao/")).count();
		}).sum();
	}

	/** Nút "Tu Vi" có ở màn phím G vừa dựng không. */
	private static boolean nutG(ServerPlayer p) throws Exception {
		ManHinh.mo(p, "viec");
		Map<?, ?> cua = (Map<?, ?>) ((Map<?, ?>) truong(ManHinh.class, "DA_GUI").get(null)).get(p.getUUID());
		return ((Set<?>) cua.get("viec")).contains("tuvi");
	}

	private static void bom(ServerPlayer p, Dao d, String loai, double diem) {
		TuVi.cong(p, d, "bom-" + loai, diem, true);
	}

	private static void xp(ServerPlayer p, int so) {
		p.setExperienceLevels(0);
		p.setExperiencePoints(0);
		p.giveExperiencePoints(so);
	}

	private static void cam(ServerPlayer p, ItemStack mon) {
		p.setItemSlot(EquipmentSlot.MAINHAND, mon);
	}

	private static void pha(ServerPlayer p, BlockPos o, ItemStack cu) {
		cam(p, cu);
		p.gameMode.destroyBlock(o);
	}

	private static void datKhoi(ServerPlayer p, BlockPos nen, ItemStack mon) {
		cam(p, mon);
		p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(nen).add(0, 0.5, 0), Direction.UP, nen, false));
	}

	private static <T extends Entity> T tao(ServerLevel w, EntityType<T> loai, BlockPos o) {
		T e = loai.create(w, EntitySpawnReason.COMMAND);
		e.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
		if (e instanceof Mob m) m.setNoAi(true);
		w.addFreshEntity(e);
		return e;
	}

	private static void donVat(ServerLevel w, BlockPos san) {
		w.getEntitiesOfClass(Entity.class, new AABB(san).inflate(12), e -> !(e instanceof Player)).forEach(Entity::discard);
	}

	private static void dua(ServerPlayer p, Item mon, int so) {
		while (so > 0) {
			int n = Math.min(so, new ItemStack(mon).getMaxStackSize());
			p.getInventory().add(new ItemStack(mon, n));
			so -= n;
		}
	}

	/** Dựng mọi trang qua đúng nút bấm; trả tên trang vượt giới hạn hoặc không dựng ra JSON. */
	private static List<String> moiMan(ServerPlayer p) {
		List<String> sai = new ArrayList<>();
		for (String trang : TRANG) {
			ManTuVi.jsonCuoi = "";
			ManTuVi.bam(p, "mo:" + trang);
			if (ManTuVi.jsonCuoi.isEmpty()) {
				sai.add(trang + " khong dung");
				continue;
			}
			JsonObject o = JsonParser.parseString(ManTuVi.jsonCuoi).getAsJsonObject();
			JsonArray khoi = o.getAsJsonArray("khoi");
			int nut = o.getAsJsonArray("nut").size();
			for (JsonElement k : khoi) if (k.getAsJsonObject().has("nut")) nut += k.getAsJsonObject().getAsJsonArray("nut").size();
			int dai = ManTuVi.jsonCuoi.getBytes(StandardCharsets.UTF_8).length;
			if (khoi.size() > 200 || nut > 32 || dai >= 30_000) sai.add(trang + " " + khoi.size() + "/" + nut + "/" + dai);
		}
		return sai;
	}

	/** Văn kiếp thật: mở màn độ kiếp, nhận đủ món vào túi, bấm nộp hai lần, rồi bấm đột phá. */
	private static void quaVanKiep(ServerPlayer p, int canh, int xp, int ngoc, int thoi) throws Exception {
		p.getInventory().clearContent();
		ManTuVi.bam(p, "mo:kiep");
		boolean coNut = ManTuVi.jsonCuoi.contains("\"van\"");
		List<VanKiep.Mon> ds = VanKiep.danhSach(p, canh);
		for (VanKiep.Mon m : ds) dua(p, m.mon(), m.so());
		ManTuVi.bam(p, "van");
		long lan1 = HoSo.docSo(p, CanhGioi.KHOA_QUA);
		ManTuVi.bam(p, "van");
		kiem("van kiep canh " + canh + ": chin mon, bam hai lan thi qua", coNut && ds.size() == 9 && lan1 == 0 && HoSo.docSo(p, CanhGioi.KHOA_QUA) == canh
			&& p.getInventory().isEmpty(), coNut + " " + ds.size() + " " + lan1 + " " + HoSo.docSo(p, CanhGioi.KHOA_QUA));
		xp(p, xp);
		if (ngoc > 0) dua(p, Items.EMERALD, ngoc);
		if (thoi > 0) dua(p, Items.NETHERITE_INGOT, thoi);
		ManTuVi.bam(p, "dotpha");
		kiem("dot pha canh " + canh + ": tru dung phi", CanhGioi.cua(p) == canh && KinhNghiem.co(p) == 0 && p.getInventory().isEmpty(),
			CanhGioi.cua(p) + " " + KinhNghiem.co(p));
	}

	/** Phần sát thương Cửu Đạo đang cộng: chênh lệch giữa bật và tắt khoá sức. */
	private static double gay(ServerPlayer p, LivingEntity bo) {
		double bat = HeSoMoi.gay(p, bo);
		CongTac.dat("cuudao.suc", false);
		double tat = HeSoMoi.gay(p, bo);
		CongTac.dat("cuudao.suc", true);
		return bat - tat;
	}

	/** Điểm, cảnh, huyệt, chính đạo, tim và sát thương, để so trước và sau. */
	private static String anh(ServerPlayer p, LivingEntity bo) throws Exception {
		TuVi.xa(p);
		return nhanh(p) + " tim=" + p.getMaxHealth() + " modifier=" + soModifier(p) + " gay=" + Math.round(gay(p, bo) * 1000);
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() + 8, 200, sinh.getZ() + 40);
		// phá và đặt ở ô cạnh chỗ đứng; nen là khối đỡ ngay dưới
		BlockPos nen = san.offset(2, 0, 0), o = nen.above();
		Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		var spawn = "player " + TEN + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival";
		boolean[] cu = new boolean[4];
		UUID[] id = new UUID[1];
		Mob[] bo = new Mob[1];
		String[] luu = new String[2];
		float[] tim = new float[1];
		// sát thương của các hệ khác, để khi tắt cả hệ so tuyệt đối (lúc đó bật/tắt khoá sức không còn đổi gì)
		double[] nenGay = new double[1];
		int[] lenCap = new int[1];
		BiConsumer<ServerPlayer, Dao> goc = TuVi.khiLenCap;

		DON.add(buoc(() -> {
			TuVi.khiLenCap = goc;
			TuVi.batKipThu = null;
			SucDao.chanY = ChanY::gay;
			DoTuoi.xoaHet();
			DungMay.dat(Set.of(), Set.of());
			CongTac.dat("cuudao", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
			for (int i = 1; i < 4; i++) CongTac.dat(KHOA.get(i), cu[i]);
			CongTac.dat("cuudao", cu[0]);
			donVat(w, san);
			ServerPlayer p = ai.get();
			if (p == null) return;
			id[0] = p.getUUID();
			p.getInventory().clearContent();
			SucDao.go(p);
			ChanY.go(p);
			TreoMay.ep(id[0], null);
			TuVi.quen(id[0]);
			BuocChan.quen(id[0]);
			((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
			TuKiemCuuDaoNen.xoaThongKe(p);
			lenhMc(s, "player " + TEN + " kill");
		}));
		DON.add(doi("nguoi gia ra", 200, () -> ai.get() == null));
		DON.add(buoc(() -> {
			if (id[0] != null) {
				((Map<?, ?>) truong(HoSo.class, "BANG").get(null)).remove(id[0]);
				Path hoSo = s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so");
				if (Files.isDirectory(hoSo)) {
					try (var tep = Files.walk(hoSo)) {
						for (Path t : tep.filter(t -> Files.isRegularFile(t) && t.getFileName().toString().startsWith(id[0].toString())).toList()) Files.delete(t);
					} catch (IOException e) {
						kiem("don tep ho so thu", false, e);
					}
				}
			}
			donVat(w, san);
			for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) for (int y = 1; y >= 0; y--) w.setBlock(san.offset(x, y, z), Blocks.AIR.defaultBlockState(), 18);
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			cu[0] = CongTac.bat("cuudao");
			CongTac.dat("cuudao", true);
			for (int i = 1; i < 4; i++) cu[i] = CongTac.bat(KHOA.get(i));
			for (String k : KHOA) CongTac.dat(k, true);
			CongTac.dat("cuudao", false);
			for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) w.setBlock(san.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 18);
			lenhMc(s, spawn);
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> ai.get() != null));
		cho(110); // đồ phát lúc vào tới muộn
		lam(() -> {
			ServerPlayer p = ai.get();
			id[0] = p.getUUID();
			TreoMay.ep(id[0], false);
			p.setGameMode(GameType.SURVIVAL);
			p.getInventory().clearContent();
			boolean lenh = LenhChoi.chay(p, "tuvi");
			boolean nut = nutG(p);
			ManTuVi.bam(p, "khaimo");
			kiem("tat cong tac: khong co lenh, khong co nut G, khong ghi ho so", !lenh && !nut && nhanh(p).equals("{}"), lenh + " " + nut + " " + nhanh(p));
			CongTac.dat("cuudao", true);
		});
		cho(40);
		lam(() -> {
			ServerPlayer p = ai.get();
			ManTuVi.jsonCuoi = "";
			boolean lenh = LenhChoi.chay(p, "tuvi");
			kiem("bat: /tuvi ra man khai mo, chua ghi gi", lenh && ManTuVi.jsonCuoi.contains("\"khaimo\"") && nhanh(p).equals("{}"), ManTuVi.jsonCuoi);
			TuKiemCuuDaoNen.xoaThongKe(p);
			ManTuVi.bam(p, "khaimo");
			kiem("khai mo: ghi ho so, hien nut G", HoSo.docSo(p, TuVi.KHOA_MO) > 0 && TuVi.daMo(p) && nutG(p), nhanh(p));
		});
		cho(40);

		// ---- Phàm, kiếm tu vi bằng việc thật, lên Luyện Khí, mở hai huyệt ----
		lam(() -> {
			ServerPlayer p = ai.get();
			p.getInventory().clearContent();
			TuVi.batKipThu = 1.0;
			DoTuoi.xoaHet();
			tim[0] = p.getMaxHealth();
			List<String> sai = moiMan(p);
			kiem("man o canh 0", sai.isEmpty(), sai);
			TuVi.khiLenCap = (q, d) -> {
				lenCap[0]++;
				goc.accept(q, d);
			};
			double da = TuVi.diem(p, Dao.KHAISON), xay = TuVi.diem(p, Dao.KIENTAO), vuon = TuVi.diem(p, Dao.DIENVIEN);
			datKhoi(p, nen, new ItemStack(Items.STONE_BRICKS));
			w.setBlock(o, Blocks.DIAMOND_ORE.defaultBlockState(), 18);
			pha(p, o, new ItemStack(Items.IRON_PICKAXE));
			w.setBlock(nen, Blocks.FARMLAND.defaultBlockState(), 18);
			w.setBlock(o, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7), 18);
			pha(p, o, ItemStack.EMPTY);
			w.setBlock(nen, Blocks.STONE.defaultBlockState(), 18);
			p.getInventory().clearContent();
			da = TuVi.diem(p, Dao.KHAISON) - da;
			xay = TuVi.diem(p, Dao.KIENTAO) - xay;
			vuon = TuVi.diem(p, Dao.DIENVIEN) - vuon;
			kiem("viec that: dao, xay, gat deu ra diem", da > 0 && xay > 0 && vuon > 0, da + " " + xay + " " + vuon);
			bom(p, Dao.KHAISON, "1", 600);
			bom(p, Dao.SATPHAT, "1", 300);
			kiem("len cap thi bao mot lan moi lan cong", lenCap[0] == 2, lenCap[0]);
			ManTuVi.bam(p, "mo:chinh");
			boolean nut = ManTuVi.jsonCuoi.contains("\"dotpha\"");
			xp(p, 100);
			ManTuVi.bam(p, "dotpha");
			kiem("dot pha Luyen Khi", nut && CanhGioi.cua(p) == 1 && KinhNghiem.co(p) == 0, nut + " " + CanhGioi.cua(p));
			double toc = p.getAttributeValue(Attributes.BLOCK_BREAK_SPEED), lui = p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
			ManTuVi.bam(p, "h:0:1");
			ManTuVi.bam(p, "h:1:1");
			kiem("mo hai huyet: thuoc tinh tang", Huyet.mo(p, Dao.KHAISON, 1) && Huyet.mo(p, Dao.SATPHAT, 1) && p.getAttributeValue(Attributes.BLOCK_BREAK_SPEED) > toc
				&& p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) > lui, soModifier(p));
			sai = moiMan(p);
			kiem("man o canh 1", sai.isEmpty(), sai);
		});

		// ---- Trúc Cơ ----
		lam(() -> {
			ServerPlayer p = ai.get();
			bom(p, Dao.KHAISON, "2", 1000);
			bom(p, Dao.SATPHAT, "2", 1000);
			bom(p, Dao.DIENVIEN, "2", 1100);
			quaVanKiep(p, 2, 1000, 16, 0);
			kiem("Truc Co: mau toi da +2", p.getMaxHealth() == tim[0] + 2, tim[0] + " " + p.getMaxHealth());
			List<String> sai = moiMan(p);
			kiem("man o canh 2", sai.isEmpty(), sai);
		});

		// ---- Kim Đan, chính đạo, chân ý ----
		lam(() -> {
			ServerPlayer p = ai.get();
			bom(p, Dao.KHAISON, "3", 3000);
			bom(p, Dao.SATPHAT, "3", 3500);
			bom(p, Dao.DIENVIEN, "3", 2000);
			quaVanKiep(p, 3, 4000, 64, 1);
			kiem("Kim Dan: mau toi da +4", p.getMaxHealth() == tim[0] + 4, p.getMaxHealth());
			List<String> sai = moiMan(p);
			kiem("man o canh 3", sai.isEmpty(), sai);
			ManTuVi.bam(p, "chinh:satphat");
			ManTuVi.bam(p, "h:1:2");
			ManTuVi.bam(p, "h:1:3");
			kiem("chon chinh dao", ChanY.chinh(p) == Dao.SATPHAT, HoSo.docChu(p, "cuudao.chinh"));
			bo[0] = tao(w, EntityTypes.COW, san.offset(-2, 1, -2));
			Mob quai = tao(w, EntityTypes.ZOMBIE, san.offset(0, 1, 2));
			for (String t : List.copyOf(quai.entityTags())) if (t.startsWith("dqquai.hang.")) quai.removeTag(t);
			quai.addTag("dqquai.hang.tinhnhue");
			double truoc = gay(p, bo[0]);
			quai.setHealth(0.01f); // MCEndgame tính lại đòn theo chỉ số người đánh
			quai.hurtServer(w, w.damageSources().playerAttack(p), 100_000);
			double sau = gay(p, bo[0]);
			kiem("chan y Doat The chay: sat thuong tu 4 % len dung 6 %", gan(truoc, 0.04) && gan(sau, 0.06), truoc + " " + sau);
			SucDao.chanY = q -> 0.2;
			double kep = gay(p, bo[0]);
			SucDao.chanY = ChanY::gay;
			kiem("tran sat thuong 8 %", gan(kep, 0.08), kep);
		});
		cho(200); // Đoạt Thế hết hạn

		// ---- chuỗi nút rác ----
		lam(() -> {
			ServerPlayer p = ai.get();
			donVat(w, san);
			bo[0] = tao(w, EntityTypes.COW, san.offset(-2, 1, -2));
			p.getInventory().clearContent();
			TuVi.xa(p);
			String truoc = nhanh(p);
			for (String rac : RAC) ManTuVi.bam(p, rac);
			TuVi.xa(p);
			kiem("30 chuoi nut rac: khong nem loi, ho so khong doi", RAC.length == 30 && nhanh(p).equals(truoc), truoc + " / " + nhanh(p));
			luu[0] = anh(p, bo[0]);
			lenhMc(s, "player " + TEN + " kill");
		});

		// ---- thoát, vào lại ----
		VIEC.add(doi("nguoi gia thoat", 200, () -> ai.get() == null));
		cho(20);
		lam(() -> lenhMc(s, spawn));
		VIEC.add(doi("nguoi gia vao lai", 400, () -> ai.get() != null));
		cho(110);
		lam(() -> {
			ServerPlayer p = ai.get();
			TreoMay.ep(id[0], false);
			p.getInventory().clearContent();
			String sau = anh(p, bo[0]);
			kiem("vao lai o canh 3: diem, huyet, chinh dao, tim, sat thuong nhu cu", CanhGioi.cua(p) == 3 && sau.equals(luu[0]), luu[0] + " / " + sau);

			String truoc = nhanh(p);
			lenhMc(s, "dq15-hoso xuat " + TEN);
			HoSo.ghiSo(p, "cuudao.canh", 0);
			HoSo.ghiChu(p, "cuudao.chinh", "");
			lenhMc(s, "dq15-hoso nhap " + TEN);
			kiem("xuat roi nhap dq15-hoso: nhanh cuudao trung khop", nhanh(p).equals(truoc), truoc + " / " + nhanh(p));
		});

		// ---- tải ----
		long[] mau = new long[200];
		long[] truocNs = new long[1];
		VIEC.add(i -> {
			truong(DemMs.class, "phutTruoc").setLong(null, Util.getMillis()); // hoãn kỳ chốt để số không bị đặt lại giữa chừng
			Object d = ((Map<?, ?>) truong(DemMs.class, "HE").get(null)).get("cuudao");
			long cong = d == null ? 0 : truong(d.getClass(), "cong").getLong(d);
			if (i > 0) mau[i - 1] = cong - truocNs[0];
			truocNs[0] = cong;
			return i >= mau.length;
		});
		lam(() -> {
			long[] xep = mau.clone();
			Arrays.sort(xep);
			double giua = xep[xep.length / 2] / 1e6, p95 = xep[xep.length * 95 / 100] / 1e6;
			double tb = Arrays.stream(xep).sum() / 1e6 / xep.length;
			kiem("tai cuudao moi nhip: trung vi duoi 0,05 ms, p95 duoi 1 ms", giua < 0.05 && p95 < 1, "tb " + tb + ", trung vi " + giua + ", p95 " + p95);
		});

		// ---- tắt cả hệ ----
		lam(() -> {
			ServerPlayer p = ai.get();
			luu[0] = anh(p, bo[0]);
			luu[1] = nhanh(p);
			nenGay[0] = HeSoMoi.gay(p, bo[0]) - gay(p, bo[0]);
			CongTac.dat("cuudao", false);
		});
		cho(100);
		lam(() -> {
			ServerPlayer p = ai.get();
			boolean dem = ((Map<?, ?>) truong(TuVi.class, "CHO").get(null)).containsKey(id[0]);
			kiem("tat: sau 5 giay khong modifier, khong bo dem, sat thuong het, tim ve cu", soModifier(p) == 0 && !dem && gan(HeSoMoi.gay(p, bo[0]), nenGay[0])
				&& p.getMaxHealth() == tim[0], soModifier(p) + " " + dem + " " + p.getMaxHealth());
			w.setBlock(o, Blocks.DIAMOND_ORE.defaultBlockState(), 18);
			pha(p, o, new ItemStack(Items.IRON_PICKAXE));
			datKhoi(p, nen, new ItemStack(Items.STONE_BRICKS));
			w.setBlock(o, Blocks.AIR.defaultBlockState(), 18);
			p.getInventory().clearContent();
			ManTuVi.bam(p, "h:0:1");
			boolean lenh = LenhChoi.chay(p, "tuvi");
			boolean nut = nutG(p);
			boolean trong = ((Map<?, ?>) truong(TuVi.class, "CHO").get(null)).containsKey(id[0]);
			kiem("tat: lam viec, bam nut, lenh deu khong ghi gi", !lenh && !nut && !trong && nhanh(p).equals(luu[1]), lenh + " " + nut + " " + trong);
			donVat(w, san);
			bo[0] = tao(w, EntityTypes.COW, san.offset(-2, 1, -2));
			CongTac.dat("cuudao", true);
		});
		cho(60);
		lam(() -> {
			ServerPlayer p = ai.get();
			String sau = anh(p, bo[0]);
			kiem("bat lai thi nhu cu", sau.equals(luu[0]), luu[0] + " / " + sau);
		});
		lam(TuKiemCuuDao::sangDon);
	}
}
