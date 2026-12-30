package dqboss;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.KhoiTam;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.LavaFluid;
import net.minecraft.world.phys.Vec3;

/**
 * Tuyết phủ: tuyết rơi dày dần, ai ở trong sân lâu thì bị bám chân, chạy chậm từng nấc. Lửa gỡ được: đứng gần lửa, đang cháy,
 * hoặc đánh boss bằng món hệ lửa. Không đặt khối nào, chỉ có hạt rơi và các mảng tuyết trưng bày.
 */
final class LsTuyetPhu implements LuatSan {
	/** Số tick cho một nấc, số mảng tuyết khi dày hết cỡ, nhịp soát người, tầm sưởi của lửa. */
	static final int CACH = 100, MANG = 24, NHIP = 5, TAM_LUA = 3;
	static final double CHAM = 0.06;
	/** Không quá chừng này người được vẽ tuyết rơi mỗi lượt. */
	private static final int NGUOI_VE = 6;
	private static final Identifier MA = Identifier.fromNamespaceAndPath("dq2", "ls_tuyet_phu");
	/** Trận đang chạy luật này, để tin "vừa đánh boss" tìm tới đúng trận. */
	private static final Map<Tran, Cua> DANG = new HashMap<>();
	private static boolean daNghe;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		nghe();
		Cua c = new Cua(t, Math.max(1, p.nguyen("day")));
		DANG.put(t, c);
		return c;
	}

	/** Số tick đã bị tuyết bám sau khi thêm them tick; dừng ở lúc đầy nấc. */
	static int tich(int cu, int them, int day) {
		return Math.min(day * CACH, cu + them);
	}

	static int nac(int tich, int day) {
		return Math.min(day, tich / CACH);
	}

	/** Phần tốc độ chạy cộng thêm (số âm) ở nấc này. */
	static double cham(int nac) {
		return -CHAM * nac;
	}

	static int soMang(int nac, int day) {
		return MANG * Math.clamp(nac, 0, day) / day;
	}

	/** Trong tám hệ, hệ tro là hệ lửa. */
	static boolean heLua(String he) {
		return he.equals("tro");
	}

	/** Ô lệch dx, dy, dz so với chân người có đủ gần để sưởi không. */
	static boolean trongTam(int dx, int dy, int dz) {
		return dx * dx + dz * dz <= TAM_LUA * TAM_LUA && dy >= -1 && dy <= 2;
	}

	static boolean lua(BlockState s) {
		if (s.getBlock() instanceof BaseFireBlock) return true;
		if (s.getBlock() instanceof CampfireBlock) return s.getValue(CampfireBlock.LIT);
		return s.getFluidState().getType() instanceof LavaFluid;
	}

	private static boolean monLua(ItemStack s) {
		String ma = Mon2.ma(s);
		JsonObject o = ma.isEmpty() ? null : Mon2.duLieu(ma);
		if (o != null && heLua(Json2.chu(o, "he", ""))) return true;
		return s.getEnchantments().keySet().stream().anyMatch(x -> x.is(Enchantments.FIRE_ASPECT) || x.is(Enchantments.FLAME));
	}

	private static void nghe() {
		if (daNghe) return;
		// đăng ký ở tick sau: dung() có thể chạy đúng lúc bảng tin đang duyệt danh sách người nghe
		Nhip2.sau(1, () -> {
			if (daNghe) return;
			daNghe = true;
			DlNghe.them(new DlNghe.NgheTran() {
				@Override
				public void danh(Tran t, ServerPlayer p, DamageSource s, float st) {
					Cua c = DANG.get(t);
					if (c != null) c.danh(p, s);
				}
			});
			ServerLifecycleEvents.SERVER_STOPPED.register(sv -> DANG.clear());
		});
	}

	/** Độ chậm đang áp: giữ cả đối tượng người chơi vì người giả không có trong danh sách người chơi của server. */
	private record Cham(ServerPlayer p, int nac) {}

	private static final class Cua implements Dang {
		private final Tran t;
		private final int day;
		private final Map<UUID, Integer> tich = new HashMap<>();
		private final Map<UUID, Cham> dangCham = new HashMap<>();
		private final Set<UUID> daNhac = new HashSet<>();
		private final List<Vec3> cho = new ArrayList<>();
		private final List<Entity> mang = new ArrayList<>();
		private int dem;

		Cua(Tran t, int day) {
			this.t = t;
			this.day = day;
		}

		@Override
		public void nhip(int tuoi) {
			dem++;
			if (dem % NHIP == 0) soatNguoi();
			if (dem % 10 != 0) return;
			int muc = nac(tich(0, dem, day), day); // lớp tuyết trên sân chỉ dày lên, lửa của một người không dọn được cả sân
			phu(soMang(muc, day));
			tuyetRoi(muc);
		}

		private void soatNguoi() {
			Set<UUID> con = new HashSet<>();
			for (ServerPlayer p : t.gan) {
				if (!t.trongTran(p)) continue;
				UUID u = p.getUUID();
				con.add(u);
				if (p.isOnFire() || dem % (NHIP * 2) == 0 && canhLua(p)) {
					tan(p);
					continue;
				}
				int nay = tich(tich.getOrDefault(u, 0), NHIP, day);
				tich.put(u, nay);
				bam(p, nac(nay, day));
			}
			for (UUID u : List.copyOf(tich.keySet())) if (!con.contains(u)) roi(u); // đã rời sân, gục hẳn hay thoát
		}

		private boolean canhLua(ServerPlayer p) {
			BlockPos goc = p.blockPosition();
			BlockPos.MutableBlockPos o = new BlockPos.MutableBlockPos();
			for (int dx = -TAM_LUA; dx <= TAM_LUA; dx++) for (int dz = -TAM_LUA; dz <= TAM_LUA; dz++) {
				if (!Ve.nap(t.w, goc.getX() + dx, goc.getZ() + dz)) continue;
				for (int dy = -1; dy <= 2; dy++) if (trongTam(dx, dy, dz) && lua(t.w.getBlockState(o.setWithOffset(goc, dx, dy, dz)))) return true;
			}
			return false;
		}

		/** Đặt độ chậm đúng với nấc; lên nấc mới thì báo. */
		private void bam(ServerPlayer p, int nac) {
			if (nac <= 0) return;
			AttributeInstance a = p.getAttribute(Attributes.MOVEMENT_SPEED);
			if (a == null) return;
			a.addOrUpdateTransientModifier(new AttributeModifier(MA, cham(nac), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			Cham cu = dangCham.put(p.getUUID(), new Cham(p, nac));
			if (cu != null && cu.nac >= nac) return;
			Ve.vo(t.w, p.position(), Blocks.POWDER_SNOW, 1.5, 0.7);
			if (daNhac.add(p.getUUID()))
				Chu.chat(p, "Tuyết bám chân làm bạn chậm dần. Muốn gỡ: lại gần lửa trong 3 khối, hoặc đánh boss bằng vũ khí hệ lửa. Người đang cháy cũng tan tuyết.", ChatFormatting.AQUA);
			Chu.nhanh(p, "Tuyết bám chân nấc " + nac + "/" + day + ", tìm lửa để gỡ", ChatFormatting.AQUA);
		}

		private void tan(ServerPlayer p) {
			tich.put(p.getUUID(), 0);
			if (!thaChan(p.getUUID())) return;
			Ve.am(t.w, p.position(), SoundEvents.FIRE_EXTINGUISH, 0.8, 1.3);
			Ve.hat(t.w, ParticleTypes.CLOUD, p.position().add(0, 0.3, 0), 10, 0.4, 0.02);
			Chu.nhanh(p, "Lửa làm tan tuyết bám chân", ChatFormatting.GOLD);
		}

		/** Gỡ độ chậm của một người; true: trước đó đang bị chậm. */
		private boolean thaChan(UUID u) {
			Cham c = dangCham.remove(u);
			if (c == null) return false;
			boCham(c.p);
			ServerPlayer moi = t.w.getServer().getPlayerList().getPlayer(u); // hồi sinh thì người chơi là đối tượng mới
			if (moi != null && moi != c.p) boCham(moi);
			return true;
		}

		private static void boCham(ServerPlayer p) {
			AttributeInstance a = p.getAttribute(Attributes.MOVEMENT_SPEED);
			if (a != null) a.removeModifier(MA);
		}

		private void roi(UUID u) {
			thaChan(u);
			tich.remove(u);
		}

		void danh(ServerPlayer p, DamageSource s) {
			// thú nuôi đánh và gai giáp tự bật không phải đòn mình ra
			if (s.getEntity() != p || s.is(DamageTypes.THORNS) || !tich.containsKey(p.getUUID())) return;
			ItemStack mon = s.getWeaponItem();
			if (mon == null || mon.isEmpty()) mon = p.getMainHandItem();
			if (s.is(DamageTypeTags.IS_FIRE) || monLua(mon)) tan(p);
		}

		/** Cho đủ số mảng tuyết; mảng bị mất (chunk nạp lại) thì dựng lại. */
		private void phu(int so) {
			if (so <= 0) return;
			if (cho.isEmpty()) {
				if (dem % CACH != 0) return;
				cho.addAll(LsCayHoi.cho(t, MANG, 2.5, t.banKinh() - 4, 2.2, x -> true));
			}
			while (mang.size() < Math.min(so, cho.size())) mang.add(ve(cho.get(mang.size())));
			if (dem % 40 != 0) return;
			for (int i = 0; i < mang.size(); i++) if (LsCayHoi.mat(t, mang.get(i))) {
				t.boVat(mang.get(i));
				mang.set(i, ve(cho.get(i)));
			}
		}

		private Entity ve(Vec3 c) {
			return t.vat(Ve.khoi(t.w, "snow", c.add(0, 0.01, 0), 2.2), LsCayHoi.SONG);
		}

		private void tuyetRoi(int muc) {
			for (int i = 0; i < Math.min(NGUOI_VE, t.gan.size()); i++) {
				ServerPlayer p = t.gan.get(i);
				Ve.hat(t.w, ParticleTypes.SNOWFLAKE, p.position().add(0, 3, 0), 6 + 8 * muc, 4, 1.2, 4, 0.01);
				Cham c = dangCham.get(p.getUUID());
				if (c != null) Ve.hat(t.w, ParticleTypes.SNOWFLAKE, p.position().add(0, 0.2, 0), 3 * c.nac, 0.3, 0.01);
			}
		}

		@Override
		public void don() {
			for (UUID u : List.copyOf(dangCham.keySet())) thaChan(u);
			tich.clear();
			mang.forEach(t::boVat);
			mang.clear();
			cho.clear();
			DANG.remove(t, this);
			KhoiTam.go(t.id);
		}
	}
}
