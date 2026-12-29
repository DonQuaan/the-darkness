package dqlinh;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dqboss.BossApi;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HeSoMoi;
import dqchung.HoSo;
import dqchung.TreoMay;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm lát Thức I và chiêu, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-linh-chieu, kết quả ở log, dòng [Thu]. */
final class TuKiemLinhChieu {
	private static final Logger LOG = LoggerFactory.getLogger("dqlinh");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "LinhChieuThu";
	private static final String BAN = "LinhChieuBan";
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	private static final Map<BlockPos, BlockState> CU = new LinkedHashMap<>();
	private static final List<Entity> QUAI = new ArrayList<>();
	/** Số đòn mỗi thực thể đã nhận (chỉ đếm khi bài đang chạy). */
	private static final Map<UUID, Integer> TRUNG = new HashMap<>();
	/** Ảnh khối của sân và các khối đã đổi, ghi theo chiêu đang thử. */
	private static final Map<BlockPos, BlockState> ANH = new HashMap<>();
	private static final List<String> KHOI_DOI = new ArrayList<>();
	private static String dangThu = "";
	private static float soTho;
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

	private TuKiemLinhChieu() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, nguon, goc, nhan, chan) -> {
			if (VIEC.isEmpty()) return;
			TRUNG.merge(e.getUUID(), 1, Integer::sum);
			if (e instanceof ServerPlayer) soTho = nhan;
		});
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
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-linh-chieu")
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
		LOG.info("[Thu] {} linh-chieu: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	private static void cho(int nhip) {
		VIEC.add(i -> i >= nhip);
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

	private static void goiVao(MinecraftServer s, String ten, BlockPos san) {
		lenhMc(s, "player " + ten + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
	}

	private static boolean bang(double a, double b) {
		return Math.abs(a - b) <= 1e-6 * Math.max(1, Math.abs(b));
	}

	private static Object tinh(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f.get(null);
	}

	private static void xoaHoSo(ServerPlayer p) throws Exception {
		((AttachmentTarget) p).removeAttached((AttachmentType<?>) tinh(HoSo.class, "LOAI"));
	}

	private static void datTanTinh(ServerPlayer p, long so) {
		HoSo.truTanTinh(p, HoSo.tanTinh(p));
		HoSo.congTanTinh(p, so, "thu");
	}

	private static <T extends Entity> T them(ServerLevel w, EntityType<T> loai, double x, double y, double z, float yaw) {
		T e = loai.create(w, EntitySpawnReason.COMMAND);
		e.snapTo(x, y, z, yaw, 0);
		w.addFreshEntity(e);
		QUAI.add(e);
		return e;
	}

	/** Xác khô không cháy nắng; đứng yên, 1000 máu. o là chỗ đứng so với mặt sân (x, z). */
	private static Mob quai(ServerLevel w, BlockPos san, double x, double z) {
		Mob m = them(w, EntityTypes.HUSK, san.getX() + 0.5 + x, san.getY() + 1, san.getZ() + 0.5 + z, 180);
		m.setNoAi(true);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		m.setHealth(1000);
		return m;
	}

	/** Quái không giáp, để máu mất đúng bằng số của đòn. */
	private static Mob quaiTran(ServerLevel w, BlockPos san, double x, double z) {
		Mob m = quai(w, san, x, z);
		m.getAttribute(Attributes.ARMOR).setBaseValue(0);
		return m;
	}

	private static double mat(Entity e) {
		return 1000 - ((LivingEntity) e).getHealth();
	}

	private static boolean gan(double a, double b, double sai) {
		return b > 0 && Math.abs(a - b) <= sai * b;
	}

	private static void donQuai() {
		QUAI.forEach(Entity::discard);
		QUAI.clear();
		TRUNG.clear();
	}

	private static int trung(Entity e) {
		return TRUNG.getOrDefault(e.getUUID(), 0);
	}

	/** Đưa người thử về giữa sân, nhìn hướng +Z, đeo món và chiêu của loại l, hết hồi. */
	private static void deo(ServerLevel w, ServerPlayer p, BlockPos san, LoaiLinh l) {
		donQuai();
		Chieu.huyHet();
		Chieu.HOI.clear();
		soKhoi(w, san);
		dangThu = l.ma;
		p.teleportTo(w, san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5, java.util.Set.of(), 0, 0, false);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		p.getInventory().clearContent();
		for (EquipmentSlot o : EquipmentSlot.values()) p.setItemSlot(o, ItemStack.EMPTY);
		ItemStack mon = BossApi.monHuyenThoai(l.ma, w.registryAccess());
		EquipmentSlot o = switch (l) {
			case TUONG_QUAN -> EquipmentSlot.HEAD;
			case DIEM_VUONG -> EquipmentSlot.CHEST;
			case HEO_VUONG -> EquipmentSlot.LEGS;
			case BANG_VUONG -> EquipmentSlot.FEET;
			case THACH_VE -> EquipmentSlot.OFFHAND;
			default -> EquipmentSlot.MAINHAND;
		};
		p.setItemSlot(o, mon);
		p.setHealth(p.getMaxHealth());
		HoSo.ghiSo(p, "linh.thuc." + l.ma, 1);
		ThucTinh.chon(p, l);
	}

	private static final Identifier BO_NHAN = Identifier.fromNamespaceAndPath("dqlinh", "thu_bo_nhan");

	/** Đội mũ có "increased_damage" +100 % của MCEndgame và gắn bộ nhân ATTACK_DAMAGE +50 %. */
	private static void tangSatThuong(ServerPlayer p) throws CommandSyntaxException {
		// đọc thẳng thay vì qua lệnh: sai dạng dữ liệu thì lỗi hiện ở log
		ItemStack mu = new ItemParser(p.level().registryAccess()).parse(new StringReader("minecraft:leather_helmet[mcendgame:custom_attributes=[{type:{ckey:\"increased_damage\"},tier:1,"
			+ "rolls:[{bounds:{min:1.0d,max:1.0d},percentRoll:1.0d,enhancements:{}}],slot:\"head\"}]]")).createItemStack(1);
		p.setItemSlot(EquipmentSlot.HEAD, mu);
		p.getAttribute(Attributes.ATTACK_DAMAGE).addTransientModifier(new AttributeModifier(BO_NHAN, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	private static void goBoNhan(ServerPlayer p) {
		p.getAttribute(Attributes.ATTACK_DAMAGE).removeModifier(BO_NHAN);
		p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
	}

	private static int soVat(ServerLevel w, BlockPos san) {
		return w.getEntitiesOfClass(Entity.class, new AABB(san).inflate(24), e -> !e.isRemoved() && e.entityTags().contains(Chieu.THE)).size();
	}

	private static Map<BlockPos, BlockState> chup(ServerLevel w, BlockPos san) {
		Map<BlockPos, BlockState> ra = new HashMap<>();
		for (BlockPos o : BlockPos.betweenClosed(san.offset(-16, 0, -16), san.offset(16, 8, 16))) ra.put(o.immutable(), w.getBlockState(o));
		return ra;
	}

	/** So sân với ảnh trước, gán khối đổi cho chiêu vừa thử rồi nhận trạng thái mới làm ảnh. */
	private static void soKhoi(ServerLevel w, BlockPos san) {
		if (ANH.isEmpty()) return;
		for (var e : chup(w, san).entrySet()) {
			BlockState cu = ANH.put(e.getKey(), e.getValue());
			if (cu != e.getValue()) KHOI_DOI.add(dangThu + " " + e.getKey().subtract(san).toShortString() + ": " + cu + " -> " + e.getValue());
		}
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() + 6, 200, sinh.getZ() + 6);
		Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		Supplier<ServerPlayer> ban = () -> s.getPlayerList().getPlayerByName(BAN);
		boolean[] cu = new boolean[3];
		List<UUID> ids = new ArrayList<>();
		List<Entity> hien = new ArrayList<>(); // thú nuôi, dân làng
		CU.clear();
		QUAI.clear();
		TRUNG.clear();
		ANH.clear();
		KHOI_DOI.clear();

		DON.add(buoc(() -> {
			Chieu.tocDoThu = 1;
			Chieu.huyHet();
			HeSoMoi.go("thu-lap");
			donQuai();
			hien.forEach(Entity::discard);
			CU.forEach((p, st) -> w.setBlock(p, st, 18));
			CU.clear();
			CongTac.dat("linh", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
			CongTac.dat("linh.satthuong", cu[1]);
			CongTac.dat("linh.chieu", cu[2]);
			CongTac.dat("linh", cu[0]);
			CauHinh.doc(DqLinh.tepCauHinh());
			for (String n : new String[] {TEN, BAN}) {
				ServerPlayer p = s.getPlayerList().getPlayerByName(n);
				if (p == null) continue;
				Guc.ep(p, false);
				TreoMay.ep(p.getUUID(), null);
				Hon.quen(p.getUUID());
				Chieu.HOI.remove(p.getUUID());
				Chieu.GIAO_CHIEN.remove(p.getUUID());
				p.setShiftKeyDown(false);
				p.getInventory().clearContent();
				for (EquipmentSlot o : EquipmentSlot.values()) p.setItemSlot(o, ItemStack.EMPTY);
				p.removeAllEffects();
				xoaHoSo(p);
				lenhMc(s, "player " + n + " kill");
			}
		}));
		DON.add(doi("nguoi gia ra", 200, () -> ai.get() == null && ban.get() == null));
		DON.add(buoc(() -> {
			for (UUID id : ids) {
				((Map<?, ?>) tinh(HoSo.class, "BANG")).remove(id);
				Path goc = s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so");
				Files.deleteIfExists(goc.resolve("xuat/" + id + ".json"));
				Files.deleteIfExists(goc.resolve("ban-sao/" + id + ".json"));
			}
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			cu[0] = CongTac.bat("linh");
			CongTac.dat("linh", true);
			cu[1] = CongTac.bat("linh.satthuong");
			cu[2] = CongTac.bat("linh.chieu");
			CongTac.dat("linh.satthuong", false);
			CongTac.dat("linh.chieu", true);
			CauHinh.doc(Path.of("khong-co-tep-nay")); // số mặc định
			goiVao(s, TEN, san);
			goiVao(s, BAN, san);
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> ai.get() != null && ban.get() != null));
		lam(() -> {
			for (BlockPos o : BlockPos.betweenClosed(san.offset(-18, 0, -18), san.offset(18, 0, 18))) {
				CU.put(o.immutable(), w.getBlockState(o));
				w.setBlock(o, Blocks.STONE.defaultBlockState(), 18);
			}
			for (ServerPlayer p : List.of(ai.get(), ban.get())) {
				ids.add(p.getUUID());
				TreoMay.ep(p.getUUID(), false);
				xoaHoSo(p);
				p.getInventory().clearContent();
			}
			ai.get().teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			ban.get().teleportTo(san.getX() - 4.5, san.getY() + 1, san.getZ() + 0.5);
		});
		cho(10);

		// Thức I
		lam(() -> {
			ServerPlayer p = ai.get();
			LoaiLinh l = LoaiLinh.PHARAOH;
			Hon.dat(p, l, Hon.tong(9));
			datTanTinh(p, 500);
			boolean a = ThucTinh.mo(p, l);
			long tt = HoSo.tanTinh(p);
			Hon.dat(p, l, Hon.tong(10));
			datTanTinh(p, 149);
			boolean b = ThucTinh.mo(p, l);
			kiem("cap 9 hoac 149 Tan Tinh: tu choi, khong tru", !a && !b && tt == 500 && HoSo.tanTinh(p) == 149 && !Hon.daThuc(p, l), a + " " + b + " " + tt + " " + HoSo.tanTinh(p));
			datTanTinh(p, 500);
			boolean c = ThucTinh.mo(p, l);
			long sau = HoSo.tanTinh(p);
			boolean d = ThucTinh.mo(p, l);
			kiem("du thi tru dung 150, lan hai khong tru", c && !d && sau == 350 && HoSo.tanTinh(p) == 350 && Hon.daThuc(p, l), c + " " + d + " " + sau + " " + HoSo.tanTinh(p));
			Hon.dat(p, LoaiLinh.THUONG_GAN, Hon.tong(10));
			boolean e = ThucTinh.mo(p, LoaiLinh.THUONG_GAN);
			kiem("mon thuong: tu choi", !e && HoSo.tanTinh(p) == 350 && !ThucTinh.chon(p, LoaiLinh.THUONG_GAN) && !ThucTinh.chon(p, LoaiLinh.THO_MO), e + " " + HoSo.tanTinh(p));

			// bạn, sói có chủ, dân làng đứng sẵn giữa vùng chiêu suốt 12 chiêu
			TamableAnimal soi = EntityTypes.WOLF.create(w, EntitySpawnReason.COMMAND);
			soi.snapTo(san.getX() + 1.5, san.getY() + 1, san.getZ() + 2.5, 0, 0);
			soi.tame(p);
			soi.setNoAi(true);
			Mob dan = EntityTypes.VILLAGER.create(w, EntitySpawnReason.COMMAND);
			dan.snapTo(san.getX() - 0.5, san.getY() + 1, san.getZ() + 2.5, 0, 0);
			dan.setNoAi(true);
			w.addFreshEntity(soi);
			w.addFreshEntity(dan);
			hien.add(soi);
			hien.add(dan);
		});
		cho(20); // bối cảnh yên rồi mới chụp
		lam(() -> {
			ANH.putAll(chup(w, san));
			dangThu = "boi canh";
		});

		// Rễ
		lam(() -> {
			ServerPlayer p = ai.get();
			deo(w, p, san, LoaiLinh.MOC_TINH);
			Mob gan = quai(w, san, 0, 4.8), xa = quai(w, san, 0, 5.3), boss = quai(w, san, 3, 0);
			boss.addTag("dqboss.thu");
			boolean ok = Chieu.dung(p);
			MobEffectInstance e = gan.getEffect(MobEffects.SLOWNESS);
			kiem("moc_tinh: troi trong 5 khoi, 40 nhip", ok && e != null && e.getDuration() == 40 && e.getAmplifier() == 9 && !xa.hasEffect(MobEffects.SLOWNESS),
				ok + " " + e + " " + xa.hasEffect(MobEffects.SLOWNESS));
			kiem("boss khong bi troi", !boss.hasEffect(MobEffects.SLOWNESS), boss.getActiveEffects());
		});

		// quái còn AI đang nhắm người thử: đo quãng rời chỗ suốt 2 giây (vận tốc còn lẻ do xô nhau thì không phải đi được)
		Vec3[] goc = new Vec3[1];
		double[] xaNhat = new double[1];
		lam(() -> {
			ServerPlayer p = ai.get();
			deo(w, p, san, LoaiLinh.MOC_TINH);
			Mob m = quai(w, san, 0, 4);
			m.setNoAi(false);
			m.setTarget(p);
			goc[0] = m.position();
			xaNhat[0] = 0;
			Chieu.dung(p);
		});
		VIEC.add(i -> {
			Entity m = QUAI.getFirst();
			xaNhat[0] = Math.max(xaNhat[0], Math.hypot(m.getX() - goc[0].x, m.getZ() - goc[0].z));
			// như một cú vồ: bị đẩy khỏi chỗ 0,6 khối thì nhịp sau phải về
			if (i == 10) m.setPos(m.getX() + 0.6, m.getY(), m.getZ());
			return i >= 38;
		});
		lam(() -> kiem("moc_tinh: quai bi troi khong roi qua 0,3 khoi trong 2 giay", xaNhat[0] <= 0.3, xaNhat[0]));
		cho(30);
		lam(() -> {
			Entity m = QUAI.getFirst();
			double di = Math.hypot(m.getX() - goc[0].x, m.getZ() - goc[0].z);
			kiem("moc_tinh: het troi thi quai di lai", di > 0.5, di);
		});

		// Làm chậm và yếu
		lam(() -> {
			ServerPlayer p = ai.get();
			deo(w, p, san, LoaiLinh.THO_MO);
			Mob gan = quai(w, san, 0, 3.8), xa = quai(w, san, 0, 4.3), boss = quai(w, san, 3, 0);
			boss.addTag("dqboss.thu");
			boolean ok = Chieu.dung(p);
			MobEffectInstance cham = gan.getEffect(MobEffects.SLOWNESS), yeu = gan.getEffect(MobEffects.WEAKNESS);
			kiem("tho_mo: cham va yeu trong 4 khoi, 30 nhip", ok && cham != null && yeu != null && cham.getDuration() == 30 && yeu.getDuration() == 30
				&& xa.getActiveEffects().isEmpty() && boss.getActiveEffects().isEmpty(), cham + " " + yeu + " " + xa.getActiveEffects() + " " + boss.getActiveEffects());
		});

		// Vệt nắng. Món của chiêu để tay kia, tay chính cầm gậy: sát thương không được theo món đang cầm
		double[] so = new double[1];
		double[] nen = new double[1];
		lam(() -> {
			ServerPlayer p = ai.get();
			deo(w, p, san, LoaiLinh.PHARAOH);
		});
		cho(3); // thuộc tính của món lên người sau một nhịp
		lam(() -> {
			ServerPlayer p = ai.get();
			so[0] = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
			p.setItemSlot(EquipmentSlot.OFFHAND, p.getMainHandItem().copy());
			p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
		});
		cho(3);
		lam(() -> {
			ServerPlayer p = ai.get();
			List<Mob> ds = new ArrayList<>();
			for (double z : new double[] {1, 2, 3, 4, 5, 6, 7, 9.5}) ds.add(quaiTran(w, san, 0, z));
			boolean ok = Chieu.dung(p);
			List<Integer> don = ds.stream().map(TuKiemLinhChieu::trung).toList();
			kiem("pharaoh: 6 con gan nhat, moi con mot don, khong qua 8 khoi", ok && don.equals(List.of(1, 1, 1, 1, 1, 1, 0, 0)), don);
			kiem("pharaoh: nguoi chua danh lan nao, tay cam gay, mau mat dung sat thuong Kiem Mat Troi (+-5%)",
				ds.subList(0, 6).stream().allMatch(m -> gan(mat(m), so[0], 0.05)) && mat(ds.get(6)) == 0, so[0] + " / " + ds.stream().map(TuKiemLinhChieu::mat).toList());
		});

		// Đồ có "tăng sát thương" +100 % của MCEndgame và một bộ nhân thuộc tính: đòn chiêu vẫn ra đúng số
		lam(() -> deo(w, ai.get(), san, LoaiLinh.PHARAOH));
		cho(3);
		lam(() -> {
			ServerPlayer p = ai.get();
			so[0] = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
			Mob m = quaiTran(w, san, 0, 2);
			m.hurtServer(w, p.damageSources().playerAttack(p), 5);
			nen[0] = mat(m);
			donQuai();
			tangSatThuong(p);
		});
		cho(30); // hồi đòn đánh thường
		lam(() -> {
			ServerPlayer p = ai.get();
			Mob m = quaiTran(w, san, 0, 2);
			m.hurtServer(w, p.damageSources().playerAttack(p), 5);
			kiem("bo thu: mu tang sat thuong that su lam don thuong manh hon", nen[0] > 0 && mat(m) > 1.5 * nen[0], nen[0] + " -> " + mat(m));
			donQuai();
			Mob dich = quaiTran(w, san, 0, 3);
			boolean ok = Chieu.dung(p);
			kiem("pharaoh: do co chi so MCEndgame va bo nhan thuoc tinh, don chieu van dung so (+-1%)", ok && trung(dich) == 1 && gan(mat(dich), so[0], 0.01), so[0] + " / " + mat(dich));
			goBoNhan(p);
		});

		// Đội +5 %
		lam(() -> {
			ServerPlayer p = ai.get(), q = ban.get();
			deo(w, p, san, LoaiLinh.TUONG_QUAN);
			Mob m = quai(w, san, 0, 3);
			q.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() - 16.5);
			double nenQ = HeSoMoi.gay(q, m), nenP = HeSoMoi.gay(p, m);
			Chieu.dung(p);
			double xa = HeSoMoi.gay(q, m) - nenQ;
			Chieu.HOI.clear();
			q.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() - 14.5);
			boolean ok = Chieu.dung(p);
			double gan = HeSoMoi.gay(q, m) - nenQ, minh = HeSoMoi.gay(p, m) - nenP;
			kiem("tuong_quan: doi trong 16 khoi duoc +0,05 sat thuong", ok && xa == 0 && bang(gan, 0.05) && bang(minh, 0.05), ok + " " + xa + " " + gan + " " + minh);
			q.teleportTo(san.getX() - 4.5, san.getY() + 1, san.getZ() + 0.5);
		});
		cho(162);
		lam(() -> {
			Mob m = (Mob) QUAI.getFirst();
			double p = HeSoMoi.gay(ai.get(), m), q = HeSoMoi.gay(ban.get(), m);
			kiem("tuong_quan: het sau 8 giay", p == 0 && q == 0, p + " " + q);
		});

		// Húc
		lam(() -> {
			ServerPlayer p = ai.get();
			deo(w, p, san, LoaiLinh.HEO_VUONG);
			Mob m = quai(w, san, 0.3, 4), boss = quai(w, san, -0.3, 3);
			boss.addTag("dqboss.thu");
			double z0 = p.getZ();
			boolean ok = Chieu.dung(p);
			kiem("heo_vuong: huc 6 khoi, hat quai, khong mat mau", ok && bang(p.getZ() - z0, 6) && m.getDeltaMovement().z > 0.5 && m.getDeltaMovement().y > 0 && m.getHealth() == 1000,
				(p.getZ() - z0) + " " + m.getDeltaMovement() + " " + m.getHealth());
			kiem("boss khong bi hat", boss.getDeltaMovement().horizontalDistance() < 1e-6, boss.getDeltaMovement());
		});

		// Tốc độ
		lam(() -> {
			ServerPlayer p = ai.get();
			deo(w, p, san, LoaiLinh.BANG_VUONG);
			p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 200, 1));
			p.setTicksFrozen(100);
			boolean ok = Chieu.dung(p);
			MobEffectInstance e = p.getEffect(MobEffects.SPEED);
			kiem("bang_vuong: Toc do II 100 nhip, go cham va dong bang", ok && e != null && e.getDuration() == 100 && e.getAmplifier() == 1
				&& !p.hasEffect(MobEffects.SLOWNESS) && p.getTicksFrozen() == 0, e + " " + p.getTicksFrozen());
		});

		// Sét
		lam(() -> {
			ServerPlayer p = ai.get();
			deo(w, p, san, LoaiLinh.LOI_DIEU);
		});
		cho(3);
		lam(() -> {
			ServerPlayer p = ai.get();
			so[0] = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
			p.setItemSlot(EquipmentSlot.OFFHAND, p.getMainHandItem().copy());
			p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
		});
		cho(3);
		lam(() -> {
			ServerPlayer p = ai.get();
			quaiTran(w, san, 2.6, 0);
			quaiTran(w, san, 3.6, 0);
			kiem("loi_dieu: bat duoc", Chieu.dung(p) && QUAI.stream().allMatch(e -> trung(e) == 0), trung(QUAI.getFirst()));
			p.teleportTo(san.getX() + 0.5, san.getY() + 6, san.getZ() + 0.5);
		});
		VIEC.add(doi("set sau cu roi", 80, () -> trung(QUAI.getFirst()) > 0));
		cho(5);
		lam(() -> {
			kiem("loi_dieu: cu roi ke goi set, mot don trong 3 khoi", trung(QUAI.get(0)) == 1 && trung(QUAI.get(1)) == 0, trung(QUAI.get(0)) + " " + trung(QUAI.get(1)));
			kiem("loi_dieu: mau mat dung sat thuong Chuy Thien Loi (+-5%)", gan(mat(QUAI.get(0)), so[0], 0.05) && mat(QUAI.get(1)) == 0, so[0] + " / " + mat(QUAI.get(0)));
		});

		// Hồi máu
		lam(() -> {
			ServerPlayer p = ai.get(), q = ban.get();
			deo(w, p, san, LoaiLinh.HAI_VUONG);
			q.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() - 7);
			p.setHealth(10);
			q.setHealth(10);
			boolean ok = Chieu.dung(p);
			float a = p.getHealth(), b = q.getHealth();
			Chieu.HOI.clear();
			q.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() - 8.5);
			q.setHealth(10);
			Chieu.dung(p);
			kiem("hai_vuong: hoi 4 mau cho nguoi trong 8 khoi", ok && a == 14 && b == 14 && q.getHealth() == 10, a + " " + b + " " + q.getHealth());
			q.setHealth(q.getMaxHealth());
			q.teleportTo(san.getX() - 4.5, san.getY() + 1, san.getZ() + 0.5);
		});

		// Vách
		List<Projectile> dan = new ArrayList<>();
		lam(() -> {
			ServerPlayer p = ai.get();
			deo(w, p, san, LoaiLinh.THACH_VE);
			Mob chu = quai(w, san, 8, 8);
			dan.clear();
			// trước mặt, sau lưng, quá 4 khối, không có chủ
			for (double z : new double[] {3, -3, 6, 2}) {
				Projectile a = them(w, EntityTypes.ARROW, san.getX() + 0.5, san.getY() + 2, san.getZ() + 0.5 + z, 0);
				a.setNoGravity(true);
				if (z != 2) a.setOwner(chu);
				dan.add(a);
			}
			kiem("thach_ve: dung vach", Chieu.dung(p) && soVat(w, san) == 1, soVat(w, san));
		});
		cho(3);
		lam(() -> kiem("thach_ve: chi xoa dan cua quai trong 4 khoi phia truoc", dan.get(0).isRemoved() && !dan.get(1).isRemoved() && !dan.get(2).isRemoved() && !dan.get(3).isRemoved(),
			dan.stream().map(Entity::isRemoved).toList()));
		cho(80);
		lam(() -> kiem("thach_ve: vach mat sau 4 giay", soVat(w, san) == 0, soVat(w, san)));

		// Lặp đòn: đổi sang rìu sau đòn gốc, lượng máu của đòn lặp vẫn như đòn gốc
		lam(() -> {
			ServerPlayer p = ai.get();
			deo(w, p, san, LoaiLinh.NUOT_SANG);
		});
		cho(3);
		lam(() -> {
			ServerPlayer p = ai.get();
			Mob m = quaiTran(w, san, 0, 2);
			Chieu.dung(p);
			m.damageCooldownTime = 0;
			m.hurtServer(w, p.damageSources().playerAttack(p), 5);
			so[0] = mat(m);
			p.setItemSlot(EquipmentSlot.OFFHAND, p.getMainHandItem().copy());
			p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_AXE));
		});
		cho(9);
		lam(() -> kiem("nuot_sang: chua lap truoc 11 nhip", trung(QUAI.getFirst()) == 1 && so[0] > 0 && mat(QUAI.getFirst()) == so[0], trung(QUAI.getFirst()) + " " + so[0]));
		cho(6);
		lam(() -> kiem("nuot_sang: lap dung mot lan, dung luong mau cua don goc du da doi mon", trung(QUAI.getFirst()) == 2 && gan(mat(QUAI.getFirst()) - so[0], so[0], 0.01),
			trung(QUAI.getFirst()) + " goc " + so[0] + " lap " + (mat(QUAI.getFirst()) - so[0])));
		cho(20);
		lam(() -> kiem("nuot_sang: khong lap lan nua", trung(QUAI.getFirst()) == 2 && gan(mat(QUAI.getFirst()), 2 * so[0], 0.01), mat(QUAI.getFirst())));

		// Lặp đòn khi người đánh có bộ nhân và hệ số của HeSoMoi, quái còn giáp: đòn lặp bằng đúng đòn gốc
		lam(() -> deo(w, ai.get(), san, LoaiLinh.NUOT_SANG));
		cho(3);
		lam(() -> tangSatThuong(ai.get()));
		cho(30);
		lam(() -> {
			ServerPlayer p = ai.get();
			HeSoMoi.dangKyGay("thu-lap", 0.5, (q, nan) -> 0.5);
			Mob m = quai(w, san, 0, 2);
			Chieu.dung(p);
			m.damageCooldownTime = 0;
			m.hurtServer(w, p.damageSources().playerAttack(p), 5);
			so[0] = mat(m);
		});
		cho(15);
		lam(() -> {
			Entity m = QUAI.getFirst();
			kiem("nuot_sang: co bo nhan, don lap bang dung don goc (ti le 1,0)", trung(m) == 2 && so[0] > 0 && gan(mat(m) - so[0], so[0], 0.01),
				trung(m) + " goc " + so[0] + " lap " + (mat(m) - so[0]));
			HeSoMoi.go("thu-lap");
			goBoNhan(ai.get());
		});

		// Lặp đòn với thương cường hoá cấp 10: phần nhân theo món áp cho cả đòn lặp
		lam(() -> deo(w, ai.get(), san, LoaiLinh.NUOT_SANG));
		cho(3);
		lam(() -> CustomData.update(DataComponents.CUSTOM_DATA, ai.get().getMainHandItem(), x -> x.putInt("giap_vk", 10)));
		cho(30);
		lam(() -> {
			ServerPlayer p = ai.get();
			Mob m = quai(w, san, 0, 2);
			Chieu.dung(p);
			m.damageCooldownTime = 0;
			m.hurtServer(w, p.damageSources().playerAttack(p), 5);
			so[0] = mat(m);
		});
		cho(15);
		lam(() -> {
			Entity m = QUAI.getFirst();
			kiem("nuot_sang: thuong cuong hoa, don lap bang don goc", trung(m) == 2 && so[0] > 0 && gan(mat(m) - so[0], so[0], 0.01),
				trung(m) + " goc " + so[0] + " lap " + (mat(m) - so[0]));
		});

		// Đòn kế bị khiên đỡ (sau một đòn thường cùng con quái): đòn lặp không được mang số của đòn trước
		lam(() -> deo(w, ai.get(), san, LoaiLinh.NUOT_SANG));
		cho(30);
		lam(() -> {
			ServerPlayer p = ai.get();
			Mob m = quai(w, san, 0, 2);
			m.hurtServer(w, p.damageSources().playerAttack(p), 5);
			so[0] = mat(m);
			m.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
			m.startUsingItem(InteractionHand.OFF_HAND);
		});
		cho(30);
		lam(() -> {
			ServerPlayer p = ai.get();
			Mob m = (Mob) QUAI.getFirst();
			Chieu.dung(p);
			m.damageCooldownTime = 0;
			m.hurtServer(w, p.damageSources().playerAttack(p), 5);
			kiem("bo thu: khien cua quai do duoc don", so[0] > 0 && mat(m) == so[0], so[0] + " -> " + mat(m));
			m.stopUsingItem(); // hạ khiên trước khi đòn lặp tới, để số của đòn lặp lộ ra
		});
		cho(15);
		lam(() -> kiem("nuot_sang: don bi do thi don lap bang 0", mat(QUAI.getFirst()) == so[0], so[0] + " -> " + mat(QUAI.getFirst()) + ", so lan trung " + trung(QUAI.getFirst())));

		// Hoàn đòn: đòn vật lý lên người mặc giáp, số trước giáp lớn hơn hẳn máu thực mất
		lam(() -> {
			ServerPlayer p = ai.get();
			deo(w, p, san, LoaiLinh.DIEM_VUONG);
			p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
			p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
			p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
		});
		cho(65);
		lam(() -> {
			ServerPlayer p = ai.get();
			Mob m = quai(w, san, 0, 2);
			m.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(16);
			p.setHealth(20);
			p.damageCooldownTime = 0;
			soTho = 0;
			p.hurtServer(w, w.damageSources().mobAttack(m), 16);
			float chiu = 20 - p.getHealth(), truoc = p.getHealth();
			boolean ok = Chieu.dung(p);
			float hoi = p.getHealth() - truoc;
			kiem("diem_vuong: hoan 30% mau thuc mat, khong theo so truoc giap", ok && chiu > 0 && soTho * 0.3f > hoi + 0.5f && bang(hoi, Math.min(6, chiu * 0.3f)),
				"mat " + chiu + " truoc giap " + soTho + " hoi " + hoi);
			Chieu.HOI.clear();
			for (int i = 0; i < 2; i++) {
				p.setHealth(20);
				p.damageCooldownTime = 0;
				p.hurtServer(w, p.damageSources().magic(), 18);
			}
			p.setHealth(5);
			Chieu.dung(p);
			kiem("diem_vuong: toi da 6 mau", bang(p.getHealth(), 11), p.getHealth());
			p.setHealth(20);
		});

		// Dịch chuyển
		lam(() -> {
			ServerPlayer p = ai.get();
			deo(w, p, san, LoaiLinh.HU_KHONG);
			quai(w, san, 0, 8);
			boolean ok = Chieu.dung(p);
			double z = p.getZ() - (san.getZ() + 0.5);
			kiem("hu_khong: ra sau lung muc tieu", ok && z > 9 && z < 11 && w.noCollision(p), ok + " " + z);

			deo(w, p, san, LoaiLinh.HU_KHONG);
			quai(w, san, 0, 13);
			kiem("hu_khong: muc tieu qua 12 khoi thi khong chay, khong tinh hoi", !Chieu.dung(p) && Chieu.conHoi(p) == 0, Chieu.conHoi(p));

			deo(w, p, san, LoaiLinh.HU_KHONG);
			quai(w, san, 0, 8);
			List<BlockPos> tuong = new ArrayList<>();
			for (BlockPos o : BlockPos.betweenClosed(san.offset(-3, 1, 4), san.offset(3, 4, 4))) tuong.add(o.immutable());
			for (BlockPos o : tuong) w.setBlock(o, Blocks.STONE.defaultBlockState(), 18);
			double z0 = p.getZ();
			boolean xuyen = Chieu.dung(p);
			double z1 = p.getZ();
			for (BlockPos o : tuong) w.setBlock(o, Blocks.AIR.defaultBlockState(), 18);
			// bịt mọi chỗ đứng sau lưng mục tiêu
			tuong.clear();
			for (BlockPos o : BlockPos.betweenClosed(san.offset(-1, 1, 9), san.offset(1, 3, 11))) tuong.add(o.immutable());
			for (BlockPos o : tuong) w.setBlock(o, Blocks.STONE.defaultBlockState(), 18);
			boolean vaoKhoi = Chieu.dung(p);
			double z2 = p.getZ();
			for (BlockPos o : tuong) w.setBlock(o, Blocks.AIR.defaultBlockState(), 18);
			kiem("dich chuyen khong xuyen tuong, khong vao trong khoi", !xuyen && !vaoKhoi && z1 == z0 && z2 == z0, xuyen + " " + vaoKhoi + " " + z0 + " " + z1 + " " + z2);
		});

		lam(() -> {
			ServerPlayer p = ai.get();
			deo(w, p, san, LoaiLinh.HU_KHONG);
			quai(w, san, 0, 8);
			Mob cuoi = quai(w, san, 3, 0);
			boolean len = p.startRiding(cuoi, true, false);
			double z0 = p.getZ();
			boolean a = Chieu.dung(p);
			kiem("hu_khong: dang cuoi thi tu choi, khong tinh hoi", len && !a && p.isPassenger() && p.getZ() == z0 && Chieu.conHoi(p) == 0, len + " " + a + " " + Chieu.conHoi(p));
			p.stopRiding();
		});

		// golem là boss thì được tính, golem làng thì không
		lam(() -> {
			ServerPlayer p = ai.get();
			deo(w, p, san, LoaiLinh.TUONG_QUAN);
			Mob boss = them(w, EntityTypes.IRON_GOLEM, san.getX() + 0.5, san.getY() + 1, san.getZ() + 3.5, 0);
			Mob lang = them(w, EntityTypes.IRON_GOLEM, san.getX() + 3.5, san.getY() + 1, san.getZ() + 0.5, 0);
			boss.setNoAi(true);
			lang.setNoAi(true);
			boss.addTag("dqboss.thu");
			Chieu.dung(p);
			double a = HeSoMoi.gay(p, boss), b = HeSoMoi.gay(p, lang);
			kiem("golem boss duoc tinh, golem lang thi khong", DqLinh.laQuai(boss) && !DqLinh.laQuai(lang) && bang(a, 0.05) && b == 0, a + " " + b);
		});

		lam(() -> {
			donQuai();
			Chieu.huyHet();
			soKhoi(w, san);
			ANH.clear(); // các bước sau không tính vào 12 chiêu
			kiem("12 chieu: 0 khoi doi", KHOI_DOI.isEmpty(), KHOI_DOI.size() + " " + KHOI_DOI);
			ServerPlayer q = ban.get();
			boolean lanh = q.getHealth() == q.getMaxHealth();
			for (Entity e : hien) lanh &= ((LivingEntity) e).getHealth() == ((LivingEntity) e).getMaxHealth() && e.isAlive();
			kiem("ban, thu da thuan, dan lang khong mat mau", lanh, q.getHealth() + " " + hien.stream().map(e -> ((LivingEntity) e).getHealth()).toList());
		});

		// Hồi chiêu
		lam(() -> {
			ServerPlayer p = ai.get();
			deo(w, p, san, LoaiLinh.BANG_VUONG);
			boolean a = Chieu.dung(p), b = Chieu.dung(p);
			int con = Chieu.conHoi(p);
			p.setItemSlot(EquipmentSlot.MAINHAND, BossApi.monHuyenThoai("pharaoh", w.registryAccess()));
			ThucTinh.chon(p, LoaiLinh.PHARAOH);
			boolean c = Chieu.dung(p);
			kiem("hoi 30 giay, doi mon khong ne duoc", a && !b && !c && con == 30 && Chieu.conHoi(p) > 0, a + " " + b + " " + c + " " + con);
			Chieu.tocDoThu = 100;
		});
		cho(8);
		lam(() -> {
			ServerPlayer p = ai.get();
			Chieu.tocDoThu = 1;
			kiem("het hoi thi dung lai duoc", Chieu.conHoi(p) == 0 && Chieu.dung(p), Chieu.conHoi(p));
		});

		// đang gục, bỏ món
		lam(() -> {
			ServerPlayer p = ai.get();
			deo(w, p, san, LoaiLinh.BANG_VUONG);
			boolean guc = Guc.ep(p, true);
			boolean a = Chieu.dung(p);
			Guc.ep(p, false);
			p.setHealth(p.getMaxHealth());
			p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
			boolean b = Chieu.dung(p);
			kiem("dang guc hoac bo mon ra: khong chay", guc && !a && !b && Chieu.conHoi(p) == 0, guc + " " + a + " " + b);
		});

		// Shift hai lần. Các bước lam liền nhau chạy trong CÙNG một nhịp, nên giữa hai trạng thái ngồi phải có cho().
		// {giao chiến, số lần ngồi, số nhịp đứng giữa hai lần, chiêu phải chạy}
		int cuaSo = 8; // shiftNhip mặc định
		Object[][] ca = {
			{"Shift hai lan trong giao chien: chay", true, 2, 1, true},
			{"Shift hai lan ngoai giao chien: khong chay", false, 2, 1, false},
			{"ngoi mot lan roi dung yen: khong kich", true, 1, 1, false},
			{"ngoi hai lan cach nhau qua shiftNhip nhip: khong kich", true, 2, cuaSo, false},
		};
		for (Object[] c : ca) {
			lam(() -> {
				ServerPlayer p = ai.get();
				deo(w, p, san, LoaiLinh.BANG_VUONG);
				p.setShiftKeyDown(false);
				Mob m = quai(w, san, 0, 2);
				m.hurtServer(w, p.damageSources().playerAttack(p), 1);
				if (!(boolean) c[1]) Chieu.GIAO_CHIEN.remove(p.getUUID());
			});
			cho(12); // lần ngồi của ca trước đã quá cửa sổ
			lam(() -> ai.get().setShiftKeyDown(true));
			cho(1);
			lam(() -> ai.get().setShiftKeyDown(false));
			cho((int) c[3]);
			if ((int) c[2] == 2) lam(() -> ai.get().setShiftKeyDown(true));
			cho(2);
			lam(() -> {
				ServerPlayer p = ai.get();
				p.setShiftKeyDown(false);
				int con = Chieu.conHoi(p);
				kiem((String) c[0], (boolean) c[4] == con > 0, con);
			});
		}

		// tắt giữa chừng, vật mồ côi
		lam(() -> {
			ServerPlayer p = ai.get();
			deo(w, p, san, LoaiLinh.MOC_TINH);
			Mob m = quai(w, san, 0, 3);
			Chieu.dung(p);
			Chieu.HOI.clear();
			p.setItemSlot(EquipmentSlot.OFFHAND, BossApi.monHuyenThoai("thach_ve", w.registryAccess()));
			HoSo.ghiSo(p, "linh.thuc.thach_ve", 1);
			ThucTinh.chon(p, LoaiLinh.THACH_VE);
			Chieu.dung(p);
			kiem("truoc khi tat: co hieu luc va vat", m.hasEffect(MobEffects.SLOWNESS) && soVat(w, san) == 1, soVat(w, san));
			CongTac.dat("linh.chieu", false);
		});
		cho(3);
		lam(() -> {
			Mob m = (Mob) QUAI.getFirst();
			kiem("tat linh.chieu giua chung: hieu luc va vat mat", !m.hasEffect(MobEffects.SLOWNESS) && soVat(w, san) == 0, m.getActiveEffects() + " " + soVat(w, san));
			CongTac.dat("linh.chieu", true);
			Entity moCoi = EntityTypes.BLOCK_DISPLAY.create(w, EntitySpawnReason.COMMAND);
			moCoi.snapTo(san.getX(), san.getY() + 2, san.getZ(), 0, 0);
			moCoi.addTag(Chieu.THE);
			w.addFreshEntity(moCoi);
			QUAI.add(moCoi);
		});
		cho(3);
		lam(() -> kiem("vat mo coi bi xoa khi nap", QUAI.getLast().isRemoved(), QUAI.getLast().isRemoved()));
		lam(TuKiemLinhChieu::sangDon);
	}
}
