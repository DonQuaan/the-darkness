package dq2vai;

import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.GayDon;
import dqchung.CongTac;
import dqchung.HoSo;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Bài thử trong game /dq20-thu-vai-thiet-ve: con quái đọc não đang nhắm Thiết Vệ thì mối thù của nó cũng theo về người ấy. */
final class Thu2A {
	private static final String TEN = "ThuVaiDo";
	/** Góc giữa của sàn thử, lơ lửng trên trời cho không con nào khác chen vào. */
	private static final BlockPos SAN = new BlockPos(-2600, 220, -2600);
	private static final int NUA = 8;

	private Thu2A() {}

	static void khai() {
		BaiThu2.dang("vai-thiet-ve", Thu2A::soan);
	}

	private static void soan(BaiThu2.Bai b) {
		ServerLevel w = b.s.overworld();
		Map<String, Boolean> cu = new LinkedHashMap<>();
		PiglinBrute[] q = {null};
		// mối thù đặt vào trỏ tới người không có trong thế giới, nên não vẫn giữ người đứng gần nhất làm mục tiêu
		UUID nguoiLa = UUID.randomUUID();
		Difficulty kho = w.getDifficulty();
		b.don(() -> {
			if (q[0] != null) q[0].discard();
			ServerPlayer p = b.nguoi(TEN);
			if (p != null) {
				DqVai.nhan(p, "");
				HoSo.ghiChu(p, "vai.ma", ""); // ghi thẳng: vừa giao chiến thì lệnh đổi vai còn bắt đợi
				p.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
				p.removeAllEffects();
				p.getInventory().clearContent();
			}
			san(w, false);
			List.copyOf(cu.keySet()).reversed().forEach(k -> CongTac.dat(k, cu.get(k)));
			if (kho == Difficulty.PEACEFUL) b.lenh("difficulty peaceful");
		});
		b.lam(() -> {
			for (String k : List.of("vai", "vai.thiet_ve")) { // bật khoá cha trước rồi mới đọc đúng khoá con
				cu.put(k, Bat.co(k));
				CongTac.dat(k, true);
			}
			if (Bat.co("cc.bang_thu_han")) { // cơ chế ấy cũng ghi lại mối thù, để bật thì bài không tách được phần của vai
				cu.put("cc.bang_thu_han", true);
				CongTac.dat("cc.bang_thu_han", false);
			}
			if (kho == Difficulty.PEACEFUL) b.lenh("difficulty normal");
		});
		b.goiNguoi(TEN);
		b.nghi(60);
		b.lam(() -> {
			san(w, true);
			ServerPlayer p = b.nguoi(TEN);
			p.setGameMode(GameType.SURVIVAL);
			p.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); // brute đánh mãi cũng không đẩy người ra mép sàn
			p.teleportTo(SAN.getX() + 0.5, SAN.getY() + 1, SAN.getZ() + 0.5);
			p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1200, 4, false, false));
			ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
			CustomData.update(DataComponents.CUSTOM_DATA, s, t -> {
				CompoundTag d = new CompoundTag();
				d.putString("m", "cay_thiet_ve_04");
				d.putInt("bac", 4);
				t.put("dq2", d);
			});
			p.setItemInHand(InteractionHand.MAIN_HAND, s);
			b.kiem("nhan vai thiet_ve va cam dung mon", DqVai.nhan(p, "thiet_ve") && DqVai.dangCam(p), DqVai.ma(p));
		});
		b.nghi(20); // nhịp của vai ghi nhận người đang cầm vũ khí
		b.lam(() -> {
			PiglinBrute m = EntityTypes.PIGLIN_BRUTE.create(w, EntitySpawnReason.COMMAND);
			q[0] = m;
			m.setImmuneToZombification(true);
			m.setPersistenceRequired();
			m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
			m.setHealth(500);
			m.snapTo(SAN.getX() + 3.5, SAN.getY() + 1, SAN.getZ() + 0.5, 90, 0);
			w.addFreshEntity(m);
		});
		b.nghi(30);
		b.lam(() -> {
			ServerPlayer p = b.nguoi(TEN);
			b.kiem("don cua Thiet Ve vao duoc brute", GayDon.don(p, q[0], 1), q[0].getHealth());
		});
		b.doi("brute nham Thiet Ve", 100, () -> q[0].getTarget() == b.nguoi(TEN));
		b.lam(() -> {
			ServerPlayer p = b.nguoi(TEN);
			b.kiem("Thiet Ve dang giu mat brute", VaiThietVe.nguoiGiuMat(q[0]) == p, VaiThietVe.nguoiGiuMat(q[0]));
			q[0].getBrain().setMemoryWithExpiry(MemoryModuleType.ANGRY_AT, nguoiLa, 600);
		});
		b.nghi(25); // vai giữ mắt mỗi 10 tick
		b.lam(() -> {
			ServerPlayer p = b.nguoi(TEN);
			UUID thu = q[0].getBrain().getMemory(MemoryModuleType.ANGRY_AT).orElse(null);
			b.kiem("brute dang nham Thiet Ve thi moi thu theo ve nguoi ay", q[0].getTarget() == p && p.getUUID().equals(thu),
				"dich " + (q[0].getTarget() == null ? "khong" : q[0].getTarget().getName().getString()) + ", moi thu " + (p.getUUID().equals(thu) ? "Thiet Ve" : String.valueOf(thu)));
		});
	}

	private static void san(ServerLevel w, boolean dung) {
		for (BlockPos o : BlockPos.betweenClosed(SAN.offset(-NUA, 0, -NUA), SAN.offset(NUA, 0, NUA)))
			w.setBlock(o, (dung ? Blocks.OBSIDIAN : Blocks.AIR).defaultBlockState(), 2 | 16);
	}
}
