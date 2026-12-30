package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Kho2;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Cặp boss cộng sinh: hai boss đứng gần thì hồi máu cho nhau, khó đánh hơn và đòn của con này mang thêm chiêu của con kia. */
public final class CcCapBossCongSinh implements CoChe {
	private static final class Than {
		final Mob m;
		Mob ban;
		double daHoi;
		boolean daThuong;
		int luc;
		Than(Mob m) { this.m = m; }
	}

	private final Map<UUID, Than> than = new HashMap<>();

	@Override
	public void mo(KhungCoChe k) {
		double gan = Math.clamp(k.so("gan", 10), 4, 14), hoi = k.so("hoi", 0.01), tranHoi = k.so("tran_hoi", 0.2), chiu = k.so("chiu", 0.85), chia = k.so("chia", 1.1);
		int tro = k.nguyen("tro", 6), tran = k.nguyen("tran_tro", 30), lau = k.nguyen("lau", 60);
		k.dongServer(than::clear);
		k.lopDon(d -> theo(d.doi()) instanceof Than t && t.ban != null && t.ban.isAlive() ? d.nguoiDanh() ? chiu : chia : 1);
		k.biDanh((p, e, s, st) -> {
			if (theo(e) instanceof Than t && t.ban != null && t.ban.isAlive() && !Guc.dangGuc(p)) p.addEffect(new MobEffectInstance(chieu(maBoss(t.ban.entityTags())), lau, 0));
		});
		k.moiNhip(40, s -> {
			than.values().removeIf(t -> !t.m.isAlive() || t.m.isRemoved() || Nhip2.tick() - t.luc > 1200);
			for (Than t : List.copyOf(than.values())) {
				List<ServerPlayer> ds = quanh(t.m, 32);
				if (ds.isEmpty()) continue;
				ServerLevel w = (ServerLevel) t.m.level();
				Mob cu = t.ban; // boss đang nối ở lượt trước, null là đứng riêng
				t.ban = w.getEntitiesOfClass(Mob.class, t.m.getBoundingBox().inflate(gan + 2), x -> x != t.m && x.isAlive() && !maBoss(x.entityTags()).isEmpty()
					&& lienKet(cu != null, x.distanceTo(t.m), gan)).stream().findFirst().orElse(null);
				if (t.ban != null) {
					theo(t.ban);
					double them = hoiDuoc(t.m.getHealth(), t.m.getMaxHealth(), t.daHoi, hoi, tranHoi);
					t.m.heal((float) them);
					t.daHoi += them;
					Vec3 o = t.m.position().lerp(t.ban.position(), 0.5);
					w.sendParticles(ParticleTypes.HAPPY_VILLAGER, o.x, o.y + 1.5, o.z, 16, Math.abs(t.ban.getX() - o.x) / 2, 0.2, Math.abs(t.ban.getZ() - o.z) / 2, 0);
					for (ServerPlayer p : ds) k.nhanh(p, "Hai boss đang tiếp sức cho nhau: kéo chúng cách nhau hơn " + Math.round(gan + 2) + " khối.", ChatFormatting.RED);
				} else if (cu != null && cu.isAlive() && !cu.isRemoved() && !t.daThuong) {
					t.daThuong = true;
					Than kia = than.get(cu.getUUID());
					if (kia != null) kia.daThuong = true;
					Set<ServerPlayer> caDoi = new LinkedHashSet<>(ds);
					caDoi.addAll(quanh(cu, 32)); // nhóm giữ con kia có thể đã đứng xa con này
					for (ServerPlayer p : caDoi) {
						if (Guc.dangGuc(p)) continue; // đang gục thì không kéo được con nào
						Chu.chat(p, "Hai boss đã đứt tiếp sức. Giữ chúng xa nhau rồi dồn sát thương.", ChatFormatting.GREEN);
						HoSo.congSo(p, k.khoa("tach"), 1);
						int duoc = k.tranGio(p, "tro", tro, tran);
						if (duoc > 0) k.qua(p, "nl:tro_canh", duoc);
					}
				}
			}
		});
		k.trang("minecraft:lead", (p, man) -> man.them(Khoi.dong("Hai boss đứng trong " + Math.round(gan) + " khối sẽ hồi máu cho nhau, chịu đòn kém hơn và đánh đau hơn."))
			.them(Khoi.dong("Chia đội ra: mỗi nhóm giữ một con ở một đầu sân. Tách được thì có Tro Canh."))
			.them(Khoi.dong("Số lần đội bạn đã tách được cặp: " + HoSo.docSo(p, k.khoa("tach"))).mau("gold")), (p, nut) -> {});
	}

	private Than theo(LivingEntity e) {
		if (!(e instanceof Mob m) || !m.isAlive() || maBoss(m.entityTags()).isEmpty()) return null;
		Than t = than.computeIfAbsent(m.getUUID(), u -> new Than(m));
		t.luc = Nhip2.tick();
		return t;
	}

	/** Mã boss đọc từ thẻ của thân, rỗng khi không phải boss (quái phụ và vật trang trí không có thẻ "dqboss"). */
	static String maBoss(Set<String> the) {
		if (the.contains("dqboss")) for (String s : the) if (s.startsWith("dqboss.") && !s.equals("dqboss.khongqua")) return s.substring(7);
		return "";
	}

	static List<ServerPlayer> quanh(Mob m, double r) {
		return ((ServerLevel) m.level()).players().stream().filter(p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(m) <= r * r).toList();
	}

	/** Đã nối thì phải cách thêm 2 khối mới đứt, để không chập chờn ở mép. */
	static boolean lienKet(boolean dang, double xa, double gan) {
		return xa <= (dang ? gan + 2 : gan);
	}

	static double hoiDuoc(double mau, double toiDa, double daHoi, double tiLe, double tran) {
		return Math.max(0, Math.min(Math.min(toiDa * tiLe, toiDa * tran - daHoi), toiDa - mau));
	}

	private static Holder<MobEffect> chieu(String ma) {
		JsonObject o = Kho2.mot("boss", ma);
		return switch (o == null ? "" : Json2.chu(o, "he", "")) {
			case "suong", "trieu" -> MobEffects.SLOWNESS;
			case "huyet", "tro" -> MobEffects.WEAKNESS;
			case "tich", "gai" -> MobEffects.MINING_FATIGUE;
			default -> MobEffects.GLOWING;
		};
	}
}
