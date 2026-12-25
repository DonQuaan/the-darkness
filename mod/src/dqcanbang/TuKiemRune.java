package dqcanbang;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import dqchung.CongTac;
import dqchung.Guc;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quantri.SatThuong;

/**
 * Tự kiểm phần nối lại dòng đá rune (Rune, RuneVatLyMixin), chỉ có trên server thử: lệnh dq15-tukiem-rune, kết quả ở log, dòng [Thu].
 * Đo máu mất thật của người giả và con bia. Không con nào được thả vào thế giới nên không có gì để dọn, trừ công tắc "rune".
 */
final class TuKiemRune {
	private static final Logger LOG = LoggerFactory.getLogger("dqcanbang");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final EquipmentSlot[] GIAP = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final String[] MON = {"helmet", "chestplate", "leggings", "boots"};
	private static final String CONG = "physical_damage", NHAN = "physical_damage_percent", KEP = "physical_damage_compound", LUA = "fire_damage", CHAN = "melee_damage_reduction_percent";
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	private static int dat;
	private static int hong;

	private interface Buoc {
		void chay() throws Exception;
	}

	/** Người giả ăn đòn được, đánh lúc nào cũng đầy lực, không chết thật. */
	private static final class Nguoi extends FakePlayer {
		Nguoi(ServerLevel w) {
			super(w, new GameProfile(UUID.randomUUID(), "ThuRune"));
			setPos(8, 230, 8);
			setOnGround(true);
			mau(this);
		}

		void danh(LivingEntity bia) {
			attackStrengthTicker = 1000;
			attack(bia);
		}

		@Override
		public boolean isInvulnerableTo(ServerLevel w, DamageSource s) {
			return false;
		}

		@Override
		public void die(DamageSource s) {
			// không chết thật
		}
	}

	private TuKiemRune() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> { // mỗi tick một nhóm; nhóm ném lỗi không nuốt nhóm sau
			if (VIEC.isEmpty()) return;
			try {
				VIEC.poll().chay();
			} catch (Throwable e) {
				hong++;
				LOG.error("[Thu] HONG: nem loi", e);
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-rune")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				hen(c.getSource().getServer().overworld());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	/** So với số mong đợi, lệch dưới 0,2 %. */
	private static void gan(String ten, double thay, double mong) {
		kiem(ten, thay > 0 && Math.abs(thay / mong - 1) < 0.002, "thay " + thay + ", can " + mong);
	}

	private static void hen(ServerLevel w) {
		boolean cu = CongTac.bat("rune");
		VIEC.add(() -> CongTac.dat("rune", true));
		VIEC.add(() -> chiu(w));
		VIEC.add(() -> chem(w));
		VIEC.add(() -> ban(w));
		VIEC.add(() -> quaiDanh(w));
		VIEC.add(() -> ketLieu(w));
		VIEC.add(() -> tat(w));
		VIEC.add(() -> {
			CongTac.dat("rune", cu);
			kiem("tra cong tac ve nhu cu", CongTac.bat("rune") == cu, cu);
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		});
	}

	/** Người chơi chịu đòn: tỉ số máu mất so với cùng bộ giáp không dòng. */
	private static void chiu(ServerLevel w) throws Exception {
		Mob zombie = con(w, EntityTypes.ZOMBIE), xuong = con(w, EntityTypes.SKELETON), warden = con(w, EntityTypes.WARDEN);
		DamageSource dam = w.damageSources().mobAttack(zombie), ten = w.damageSources().arrow(ten(w, xuong, new ItemStack(Items.BOW)), xuong);
		double goc = mat(w, dam, 0);
		gan("giap: bon mon can chien -16 % cham tran 30 %", mat(w, dam, 4, CHAN) / goc, 0.70);
		gan("giap: mot mon can chien -16 %", mat(w, dam, 1, CHAN) / goc, 0.84);
		gan("giap: do lai khong dong nhu cu", mat(w, dam, 0), goc);
		gan("giap: dong chong lua khong giam don dam", mat(w, dam, 4, "fire_damage_reduction_percent"), goc);
		var no = w.damageSources().explosion(null, null);
		gan("giap: no khong chu, mot mon -32 % cham tran", mat(w, no, 1, "explosion_damage_reduction_percent") / mat(w, no, 0), 0.70);
		gan("giap: ten xuong ban, mot mon -32 % cham tran", mat(w, ten, 1, "projectile_damage_reduction_percent") / mat(w, ten, 0), 0.70);
		for (DamageSource lua : List.of(w.damageSources().lava(), w.damageSources().inFire()))
			gan("giap: " + lua.getMsgId() + " khong co ke danh, mot mon -32 % cham tran", mat(w, lua, 1, "fire_damage_reduction_percent") / mat(w, lua, 0), 0.70);
		var thet = w.damageSources().sonicBoom(warden);
		gan("giap: tieng thet Warden cung duoc giam, toi da 30 %", mat(w, thet, 4, CHAN) / mat(w, thet, 0), 0.70);
	}

	/** Người chơi chém bia bằng kiếm kim cương, đủ lực, không chí mạng. */
	private static void chem(ServerLevel w) throws Exception {
		double goc = chem(w, "diamond_sword"), lua = chem(w, "diamond_sword", LUA);
		gan("kiem khong dong giu nguyen 7", goc, 7);
		gan("kiem +2,4", chem(w, "diamond_sword", CONG), 9.4);
		gan("kiem +30 %", chem(w, "diamond_sword", NHAN), 9.1);
		gan("kiem +2,4 va +30 %", chem(w, "diamond_sword", CONG, NHAN), 12.22);
		// physical_damage_compound là dòng kép: T1 cao nhất cộng 1,5 và thêm 25 %, phần trăm gộp với dòng phần trăm khác
		gan("kiem dong kep: (7 + 1,5) x 1,25", chem(w, "diamond_sword", KEP), 10.625);
		gan("kiem du ba dong: (7 + 1,5 + 2,4) x 1,55", chem(w, "diamond_sword", KEP, CONG, NHAN), 16.895);
		kiem("kiem dong lua van chay", lua > goc + 2, lua);
		gan("dong vat ly khong nhan vao phan lua", chem(w, "diamond_sword", LUA, NHAN) - 9.1, lua - goc);
		gan("cam cung ma dap thi khong cong", chem(w, "bow", NHAN), chem(w, "bow"));
		var kieu = w.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.parse("mcendgame:sweeping")));
		double[] quet = new double[2];
		for (int i = 0; i < 2; i++) {
			Nguoi p = new Nguoi(w);
			cam(p, EquipmentSlot.MAINHAND, i == 0 ? mon(w, "diamond_sword") : mon(w, "diamond_sword", NHAN));
			quet[i] = trung(w, bia(w), new DamageSource(kieu, p));
		}
		gan("don quet +30 %", quet[1] / quet[0], 1.3);
	}

	/** Mũi tên dựng thẳng, bay 3 khối mỗi tick như cung kéo căng, không chí mạng. MCEndgame làm tròn lên (sức x tốc độ) trước khi nhân phần trăm. */
	private static void ban(ServerLevel w) throws Exception {
		for (String cung : new String[] {"bow", "crossbow"}) {
			double goc = ban(w, cung);
			gan(cung + " +30 %", ban(w, cung, NHAN) / goc, 1.3);
			gan(cung + " +2,4", ban(w, cung, CONG), Math.ceil(goc + 2.4));
			gan(cung + " +2,4 va +30 %", ban(w, cung, CONG, NHAN), Math.ceil(goc + 2.4) * 1.3);
		}
	}

	/** Quái cầm kiếm có dòng: không được cộng dù đánh ai. */
	private static void quaiDanh(ServerLevel w) throws Exception {
		Mob z = con(w, EntityTypes.ZOMBIE);
		double[][] m = new double[2][2];
		for (int i = 0; i < 2; i++) {
			cam(z, EquipmentSlot.MAINHAND, i == 0 ? mon(w, "diamond_sword") : mon(w, "diamond_sword", CONG, NHAN));
			LivingEntity[] nan = {bia(w), new Nguoi(w)};
			for (int k = 0; k < 2; k++) {
				z.doHurtTarget(w, nan[k]);
				m[i][k] = nan[k].getMaxHealth() - nan[k].getHealth();
			}
		}
		gan("quai cam kiem co dong danh quai: khong cong", m[1][0], m[0][0]);
		gan("quai cam kiem co dong danh nguoi: khong cong", m[1][1], m[0][1]);
	}

	private static void ketLieu(ServerLevel w) throws Exception {
		var kieu = w.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.parse("hardcorerevival:not_rescued_in_time")));
		for (DamageSource het : List.of(new DamageSource(kieu, con(w, EntityTypes.ZOMBIE)), new DamageSource(kieu))) {
			Nguoi p = mac(w, 4, CHAN);
			float st = SatThuong.tinh(p, het, Float.MAX_VALUE);
			p.hurtServer(w, het, Float.MAX_VALUE);
			kiem("don ket lieu het gio guc giu nguyen, nguoi het mau" + (het.getEntity() == null ? ", khong ke danh" : ""), st == Float.MAX_VALUE && p.getHealth() == 0, st + ", mau con " + p.getHealth());
			Guc.ep(p, false);
		}
	}

	private static void tat(ServerLevel w) throws Exception {
		CongTac.dat("rune", false);
		DamageSource dam = w.damageSources().mobAttack(con(w, EntityTypes.ZOMBIE)), lua = w.damageSources().lava();
		gan("tat cong tac: giap ve ti so 1", mat(w, dam, 4, CHAN) / mat(w, dam, 0), 1);
		gan("tat cong tac: dung nham ve ti so 1", mat(w, lua, 4, "fire_damage_reduction_percent") / mat(w, lua, 0), 1);
		gan("tat cong tac: kiem ve 7", chem(w, "diamond_sword", CONG, NHAN), 7);
		gan("tat cong tac: cung ve nhu khong dong", ban(w, "bow", CONG, NHAN), ban(w, "bow"));
		CongTac.dat("rune", true);
		gan("bat lai: kiem lai 12,22", chem(w, "diamond_sword", CONG, NHAN), 12.22);
	}

	// ---------- dựng cảnh ----------

	/** Món có các dòng này, bậc T1 ở mức cao nhất (cùng cách ghi với tools/maythu/do_don.py). */
	private static ItemStack mon(ServerLevel w, String ten, String... dong) {
		String ds = Arrays.stream(dong).map(d -> "{\"affix_id\":\"" + d + "\",\"tier\":\"t1\",\"roll\":1}").collect(Collectors.joining(","));
		String tp = dong.length == 0 ? "" : ",\"components\":{\"runeforged:weapon_data\":{\"quality\":\"rare\",\"affixes\":[" + ds + "]},\"runeforged:weapon_balance_version\":\"0.1.1\"}";
		return ItemStack.CODEC.parse(w.registryAccess().createSerializationContext(JsonOps.INSTANCE), JsonParser.parseString("{\"id\":\"minecraft:" + ten + "\"" + tp + "}")).getOrThrow();
	}

	/** Con vật chưa thả vào thế giới thì chỉ số của món trên người không tự cộng, nên cộng ngay ở đây. */
	private static void cam(LivingEntity e, EquipmentSlot o, ItemStack s) {
		e.setItemSlot(o, s);
		s.forEachModifier(o, (a, m) -> {
			if (e.getAttribute(a) != null) e.getAttribute(a).addOrUpdateTransientModifier(m);
		});
	}

	private static void mau(LivingEntity e) {
		e.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		e.setHealth(e.getMaxHealth());
	}

	private static <T extends Mob> T con(ServerLevel w, EntityType<T> loai) {
		T e = loai.create(w, EntitySpawnReason.COMMAND);
		e.setPos(9, 230, 8);
		return e;
	}

	private static LivingEntity bia(ServerLevel w) {
		Mob b = con(w, EntityTypes.COW);
		mau(b);
		return b;
	}

	/** Người mặc bộ giáp sắt, n món đầu có dòng này. */
	private static Nguoi mac(ServerLevel w, int n, String... dong) {
		Nguoi p = new Nguoi(w);
		for (int i = 0; i < 4; i++) cam(p, GIAP[i], i < n ? mon(w, "iron_" + MON[i], dong) : mon(w, "iron_" + MON[i]));
		return p;
	}

	private static double mat(ServerLevel w, DamageSource s, int n, String... dong) {
		return trung(w, mac(w, n, dong), s);
	}

	private static double trung(ServerLevel w, LivingEntity nan, DamageSource s) {
		nan.damageCooldownTime = 0;
		nan.hurtServer(w, s, 20);
		return nan.getMaxHealth() - nan.getHealth();
	}

	private static double chem(ServerLevel w, String vk, String... dong) {
		Nguoi p = new Nguoi(w);
		cam(p, EquipmentSlot.MAINHAND, mon(w, vk, dong));
		LivingEntity b = bia(w);
		p.danh(b);
		return b.getMaxHealth() - b.getHealth();
	}

	private static double ban(ServerLevel w, String cung, String... dong) {
		Nguoi p = new Nguoi(w);
		return trung(w, bia(w), w.damageSources().arrow(ten(w, p, mon(w, cung, dong)), p));
	}

	private static Arrow ten(ServerLevel w, LivingEntity chu, ItemStack cung) {
		Arrow a = new Arrow(w, chu, new ItemStack(Items.ARROW), cung);
		a.setDeltaMovement(0, 0, 3);
		return a;
	}
}
