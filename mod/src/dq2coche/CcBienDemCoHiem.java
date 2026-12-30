package dq2coche;

import dq2nen.*;
import dqchung.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;

/** Biển đêm có hiểm: càng xa bờ càng dễ gặp ma đuốc, xoáy nước, thủy quái nhỏ; cầm đèn trên thuyền thì bớt hiểm. */
public final class CcBienDemCoHiem implements CoChe {
	private static final String THE = "dq2.coche.bien_dem";
	private static final java.util.UUID SUAT = java.util.UUID.nameUUIDFromBytes(THE.getBytes(java.nio.charset.StandardCharsets.UTF_8));

	@Override
	public void mo(KhungCoChe k) {
		int[] xa = {k.nguyen("m1", 32), k.nguyen("m2", 64), k.nguyen("m3", 112)};
		int nghi = k.nguyen("nghi", 900), thuong = k.nguyen("thuong", 6), tran = k.nguyen("tran", 36), truoc = k.nguyen("truoc", 14);
		double ti = k.so("ti", 0.05), den = k.so("den", 0.35);
		java.util.function.Consumer<ServerPlayer> qua = p -> {
			if (Guc.dangGuc(p)) return;
			Chu.nhanh(p, "Bạn đã vượt được hiểm trên biển đêm.", ChatFormatting.GREEN);
			HoSo.congSo(p, k.khoa("vuot"), 1);
			int duoc = k.tranGio(p, "thuong", thuong, tran);
			if (duoc > 0) k.qua(p, "nl:tro_canh", duoc);
		};
		k.moiNguoi(40, p -> {
			if (!(p.getVehicle() instanceof AbstractBoat boat) || Guc.dangGuc(p)) {
				k.quen(p, "muc"); // lên thuyền lại thì báo mức lại
				return;
			}
			ServerLevel w = p.level();
			int muc = muc(p, xa);
			int[] cu = k.nho(p, "muc", () -> new int[1]);
			if (muc > cu[0]) k.nhanh(p, "Biển đêm mức " + muc + (coDen(p) ? ": đèn của bạn đang xua bớt hiểm." : ": cầm đuốc hay đèn lồng để bớt hiểm."), ChatFormatting.AQUA);
			cu[0] = muc;
			if (muc == 0 || k.conHoi(p, "hiem") > 0 || p.getRandom().nextDouble() >= HiemBien.tiLe(muc, coDen(p), ti, den)) return;
			k.hoi(p, "hiem", nghi);
			int loai = HiemBien.loai(muc, p.getRandom().nextInt(6));
			// ma đuốc và xoáy hiện đủ xa để còn kịp bẻ lái; thủy quái thì trồi ngay cạnh thuyền
			Vec3 c = boat.position().add(Vec3.directionFromRotation(0, boat.getYRot() + p.getRandom().nextInt(61) - 30).scale(loai == 2 ? 8 : truoc));
			w.playSound(null, c.x, c.y, c.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.HOSTILE, 1.5f, 0.6f);
			Chu.nhanh(p, loai == 0 ? "Ma đuốc phía trước: có đèn thì chèo tới soi, không có thì chớ đuổi theo." : loai == 1 ? "Xoáy nước! Chèo ra khỏi vòng bọt kẻo bị hất khỏi thuyền." : "Thủy quái nhỏ trồi lên quanh thuyền!", ChatFormatting.LIGHT_PURPLE);
			if (loai == 2) HiemBien.thuyQuai(p, w, c, THE, SUAT);
			else Nhip2.lap(5, 48, i -> k.bat() && !p.isRemoved() && p.isAlive() && !Guc.dangGuc(p) && p.level() == w && (loai == 0 ? HiemBien.maDuoc(p, w, c, i, coDen(p), qua) : HiemBien.xoay(p, w, c, i, qua)));
		});
		k.haQuai((p, e, nguon) -> { if (e.entityTags().contains(THE)) qua.accept(p); });
		k.trang("minecraft:oak_boat", (p, man) -> man
			.them(Khoi.dong("Đi thuyền ban đêm, cách bờ hơn " + xa[0] + " ô gặp ma đuốc, hơn " + xa[1] + " ô thêm xoáy nước, hơn " + xa[2] + " ô thêm thủy quái."))
			.them(Khoi.dong("Cầm đuốc hay đèn lồng: ít gặp hơn hẳn, và chèo lại gần ma đuốc thì nó tan, để lại quà. Thấy xoáy thì chèo ra khỏi vòng bọt."))
			.them(Khoi.dong("Chỗ bạn: " + (p.getVehicle() instanceof AbstractBoat ? "mức " + muc(p, xa) : "chưa ngồi thuyền") + (coDen(p) ? ", đang cầm đèn." : ", chưa cầm đèn.")).mau(coDen(p) ? "green" : "gray"))
			.them(Khoi.dong("Đã vượt " + HoSo.docSo(p, k.khoa("vuot")) + " lần hiểm. Quà Tro Canh tối đa " + tran + " mỗi giờ chơi.").mau("gold")), (p, nut) -> {});
	}

	/** Mức xa bờ 0..3: số vòng liền nhau mà cả tám hướng đều là biển, chỉ tính ban đêm. */
	private static int muc(ServerPlayer p, int[] xa) {
		ServerLevel w = p.level();
		var o = p.blockPosition();
		if (!w.isDarkOutside() || !w.getBiome(o).is(BiomeTags.IS_OCEAN)) return 0;
		return HiemBien.muc(i -> java.util.stream.IntStream.range(0, 8).allMatch(h -> w.getBiome(o.offset((int) (xa[i] * Math.cos(h * Math.PI / 4)), 0, (int) (xa[i] * Math.sin(h * Math.PI / 4)))).is(BiomeTags.IS_OCEAN)));
	}

	private static boolean coDen(ServerPlayer p) {
		return java.util.stream.Stream.of(p.getMainHandItem(), p.getOffhandItem()).anyMatch(s -> net.minecraft.world.level.block.Block.byItem(s.getItem()).defaultBlockState().getLightEmission() >= 10);
	}

	/** Ba hiểm họa trên biển đêm và phần tính của chúng. */
	static final class HiemBien {
		static int muc(java.util.function.IntPredicate vongLaBien) {
			int n = 0;
			while (n < 3 && vongLaBien.test(n)) n++;
			return n;
		}

		static double tiLe(int muc, boolean den, double goc, double heDen) { return muc <= 0 ? 0 : goc * muc * (den ? heDen : 1); }

		/** 0 ma đuốc, 1 xoáy nước, 2 thủy quái; mức càng cao càng nhiều loại. */
		static int loai(int muc, int rut) { return Math.floorMod(rut, Math.max(1, Math.min(3, muc))); }

		/** Vận tốc cộng thêm khi thuyền cách tâm xoáy (dx, dz): kéo vào tâm và cuốn ngang một chút. */
		static double[] keo(double dx, double dz, double luc) {
			double d = Math.hypot(dx, dz);
			return d < 0.01 ? new double[2] : new double[] {(dx - dz * 0.5) / d * luc, (dz + dx * 0.5) / d * luc};
		}

		static boolean maDuoc(ServerPlayer p, ServerLevel w, Vec3 c, int i, boolean den, java.util.function.Consumer<ServerPlayer> qua) {
			w.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, c.x, c.y + 1.5 + Math.sin(i) * 0.4, c.z, 6, 0.2, 0.3, 0.2, 0.01);
			if (p.position().distanceToSqr(c) > 16) return true;
			if (den) qua.accept(p);
			else {
				Chu.nhanh(p, "Không có đèn mà tới gần ma đuốc: tối mắt và chậm lại.", ChatFormatting.RED);
				for (var h : java.util.List.of(MobEffects.DARKNESS, MobEffects.SLOWNESS)) p.addEffect(new MobEffectInstance(h, 100, 0));
			}
			return false;
		}

		static boolean xoay(ServerPlayer p, ServerLevel w, Vec3 c, int i, java.util.function.Consumer<ServerPlayer> qua) {
			for (int h = 0; h < 16; h++) w.sendParticles(ParticleTypes.SPLASH, c.x + (7 - i % 6) * Math.cos(h * Math.PI / 8 + i), c.y + 0.3, c.z + (7 - i % 6) * Math.sin(h * Math.PI / 8 + i), 2, 0.1, 0.1, 0.1, 0);
			double dx = c.x - p.getX(), dz = c.z - p.getZ(), d = Math.hypot(dx, dz);
			if (i >= 8 && d < 8 && p.getVehicle() instanceof AbstractBoat b) {
				if (d < 1.5) {
					p.stopRiding();
					Chu.nhanh(p, "Xoáy nước hất bạn khỏi thuyền!", ChatFormatting.RED);
					w.playSound(null, p.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.HOSTILE, 1.5f, 0.6f);
					return false;
				}
				double[] v = keo(dx, dz, 0.12);
				b.setDeltaMovement(b.getKnownMovement().add(v[0], 0, v[1]));
				if (b.getControllingPassenger() instanceof ServerPlayer lai && lai.connection != null) lai.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(b.getId(), b.getDeltaMovement()));
			}
			if (i == 47 && p.getVehicle() instanceof AbstractBoat) qua.accept(p); // bỏ thuyền giữa chừng thì không tính
			return true;
		}

		static void thuyQuai(ServerPlayer p, ServerLevel w, Vec3 c, String the, java.util.UUID suat) {
			for (int i = -1; i <= 1 && SuatQuai.con(suat) > 0; i += 2) {
				var m = net.minecraft.world.entity.EntityTypes.DROWNED.create(w, net.minecraft.world.entity.EntitySpawnReason.EVENT);
				if (m == null) return;
				m.snapTo(c.x + i * 2, c.y - 1, c.z, 0, 0);
				m.setCustomName(Chu.hien("Thủy Quái Nhỏ", ChatFormatting.AQUA));
				var co = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
				if (co != null) co.setBaseValue(0.7);
				m.addTag(the);
				m.setTarget(p);
				if (w.addFreshEntity(m)) SuatQuai.nhan(suat, m);
			}
		}
	}
}
