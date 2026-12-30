package dq2coche;

import dq2nen.*;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.WaterFluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Sân đấu là vũ khí: trong sân đã đánh dấu, cúi người bấm tay không vào lò lửa, cột đèn hay bờ nước để gây trạng thái lên bầy quái. Không khối nào đổi. */
public final class CcSanDauLaVuKhi implements CoChe {
	private static final Map<String, Integer> NGHI = new HashMap<>();

	/** Đạo cụ mà khối này làm được: "lua", "den", "nuoc" hoặc rỗng. */
	static String daoCu(String ten, boolean dangChay, boolean trenCot, boolean keNuoc) {
		if (ten.endsWith("campfire") || ten.endsWith("furnace") || ten.equals("smoker")) return dangChay ? "lua" : "";
		if (ten.endsWith("lantern") && !ten.equals("sea_lantern")) return trenCot ? "den" : "";
		return keNuoc ? "nuoc" : "";
	}

	/** Đạo cụ đã dùng thì nghỉ tới tick het. */
	static boolean sanSang(Integer het, int nay) {
		return het == null || nay >= het;
	}

	/** Boss không bị hất khỏi sân và chỉ chậm nhẹ, khỏi bị đạo cụ giữ chân liền tay. */
	static boolean laBoss(Set<String> the) { return the.contains("dqboss") || the.contains("dqraid.boss"); }

	@Override
	public void mo(KhungCoChe k) {
		double ban = k.so("ban_kinh", 5);
		int song = k.nguyen("giay_hieu_luc", 5) * 20, nghi = k.nguyen("giay_nghi_dao_cu", 30) * 20, hoi = k.nguyen("giay_hoi", 5) * 20;
		int tran = k.nguyen("tran_gio", 30), xaMoc = Math.min(16, k.nguyen("ban_kinh_san", 16));
		String dem = k.khoa("dem");
		k.dongServer(NGHI::clear);
		Noi.VAO_CONG_TRINH.add((p, ma, hop, quay, khoa) -> { if (k.bat()) k.<BoundingBox[]>nho(p, "ct", () -> new BoundingBox[1])[0] = hop; });
		Noi.RA_CONG_TRINH.add((p, ma, hop, quay, khoa) -> k.quen(p, "ct"));
		k.dungKhoi((p, tay, hit) -> {
			if (tay != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || Guc.dangGuc(p)) return InteractionResult.PASS;
			ServerLevel w = p.level();
			BlockPos o = hit.getBlockPos();
			String loai = daoCuTai(w, o);
			if (loai.isEmpty()) return InteractionResult.PASS;
			BoundingBox ct = k.<BoundingBox[]>nho(p, "ct", () -> new BoundingBox[1])[0];
			boolean trongSan = w.dimension().identifier().toString().equals("thapdem:san") || ct != null && ct.isInside(o)
				|| w.getPoiManager().findClosest(h -> h.value() == PoiTypes.LODESTONE.value(), o, xaMoc, PoiManager.Occupancy.ANY).isPresent();
			Vec3 tam = Vec3.atCenterOf(o);
			List<LivingEntity> quai = w.getEntitiesOfClass(LivingEntity.class, new AABB(o).inflate(ban), e -> GayDon.duoc(p, e) && e.distanceToSqr(tam) <= ban * ban);
			if (!trongSan || quai.isEmpty()) return InteractionResult.PASS;
			String cho = w.dimension().identifier() + " " + o.asLong();
			int nay = Nhip2.tick();
			if (!sanSang(NGHI.get(cho), nay)) k.nhanh(p, "Đạo cụ này chưa sẵn lại.", ChatFormatting.GRAY);
			if (!sanSang(NGHI.get(cho), nay) || !k.hoi(p, "da", hoi)) return InteractionResult.SUCCESS;
			if (k.tranGio(p, "da", 1, tran) == 0) {
				k.nhanh(p, "Giờ này bạn đã dùng đạo cụ đủ nhiều rồi.", ChatFormatting.GRAY);
				return InteractionResult.SUCCESS;
			}
			NGHI.values().removeIf(het -> het <= nay);
			NGHI.put(cho, nay + nghi);
			for (LivingEntity e : quai) tacDong(e, loai, tam, song);
			boolean lua = loai.equals("lua"), den = loai.equals("den");
			w.sendParticles(lua ? ParticleTypes.FLAME : den ? ParticleTypes.END_ROD : ParticleTypes.SPLASH, tam.x, tam.y + 0.6, tam.z, 60, ban / 3, 0.4, ban / 3, 0.05);
			w.playSound(null, o, lua ? SoundEvents.FIRECHARGE_USE : den ? SoundEvents.ANVIL_LAND : SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.8f, 1f);
			HoSo.congSo(p, dem, 1);
			k.nhanh(p, lua ? "Đá lò lửa, bầy quái bén lửa." : den ? "Kéo đổ cột đèn, bầy quái choáng váng." : "Phá bờ nước, bầy quái bị cuốn đi.", ChatFormatting.GOLD);
			return InteractionResult.SUCCESS;
		});
		k.trang("minecraft:lodestone", (p, man) -> {
			man.them(Khoi.dong("Sân đánh dấu là quanh đá dẫn đường, trong công trình lớn hoặc ở sân đấu riêng."));
			man.them(Khoi.dong("Để tay trống, cúi người rồi bấm chuột phải vào đạo cụ khi có quái đứng gần nó."));
			man.them(Khoi.muc("Lò hay lửa trại đang cháy: đốt quái").mon("minecraft:campfire")).them(Khoi.muc("Đèn lồng gắn trên cột hay dây xích: làm quái choáng và lộ hình").mon("minecraft:lantern"));
			man.them(Khoi.muc("Khối kề nước: đẩy quái ra xa và làm chậm").mon("minecraft:water_bucket")).them(Khoi.dong("Số lần đã dùng đạo cụ: " + HoSo.docSo(p, dem)));
		}, (p, nut) -> {});
	}

	private static String daoCuTai(ServerLevel w, BlockPos o) {
		BlockState s = w.getBlockState(o);
		boolean cot = laCot(w.getBlockState(o.below())) || laCot(w.getBlockState(o.above())), nuoc = false;
		if (!s.hasBlockEntity()) for (Direction d : Direction.Plane.HORIZONTAL) nuoc |= w.getFluidState(o.relative(d)).getType() instanceof WaterFluid;
		return daoCu(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath(), s.getOptionalValue(BlockStateProperties.LIT).orElse(false), cot, nuoc);
	}

	private static boolean laCot(BlockState s) {
		return s.is(BlockTags.FENCES) || s.is(BlockTags.WALLS) || BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().endsWith("chain");
	}

	private static void tacDong(LivingEntity e, String loai, Vec3 tam, int song) {
		if (loai.equals("lua")) e.igniteForSeconds(song / 20f);
		else if (loai.equals("den")) {
			e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, song, laBoss(e.entityTags()) ? 0 : 3));
			e.addEffect(new MobEffectInstance(MobEffects.GLOWING, song, 0));
		} else {
			Vec3 h = e.position().subtract(tam).horizontal().normalize();
			e.clearFire();
			e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, song, 1));
			if (!laBoss(e.entityTags())) e.push(h.x * 0.9, 0.3, h.z * 0.9);
		}
	}
}
