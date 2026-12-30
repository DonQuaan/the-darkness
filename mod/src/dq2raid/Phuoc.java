package dq2raid;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.LopDon;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import dq2raid.PhuocLuat.Muc;
import dq2raid.PhuocLuat.Nguoi;
import dq2raid.PhuocLuat.Tinh;
import dq2vai.ChieuVai;
import dqchung.Guc;
import dqchung.Khoi;
import dqchung.LenhChoi;
import dqchung.Man;
import dqchung.ManHinh;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jspecify.annotations.Nullable;

/**
 * Phước giữa đợt (CC-088): xong một đợt, mỗi người chọn một trong ba phước cho riêng mình và giữ tới hết trận.
 * Tác dụng chỉ có khi người ấy đang đứng trong sân của trận; trận xong gỡ sạch. Luật và sổ ở PhuocLuat.
 */
final class Phuoc implements Goi2, MoRaid.Nghe {
	private static final String MAN = "raid2.phuoc";
	private static final int BUOC = 10;
	/** Bằng tầm sân mà khung trận coi là "đang trong sân". */
	private static final double TAM_SAN = 64;
	private static final Random R = new Random();

	/** Chỉ số người mà phước đụng tới. */
	private record ChiSo(String khoa, Holder<Attribute> loai, AttributeModifier.Operation phep, Identifier ma) {}

	private static List<ChiSo> chiSo() {
		var nhan = AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
		var cong = AttributeModifier.Operation.ADD_VALUE;
		return List.of(cs("mau", Attributes.MAX_HEALTH, nhan), cs("mau_them", Attributes.MAX_HEALTH, cong), cs("giap", Attributes.ARMOR, cong),
			cs("toc", Attributes.MOVEMENT_SPEED, nhan), cs("toc_danh", Attributes.ATTACK_SPEED, nhan), cs("lui", Attributes.KNOCKBACK_RESISTANCE, cong));
	}

	private static ChiSo cs(String khoa, Holder<Attribute> loai, AttributeModifier.Operation phep) {
		return new ChiSo(khoa, loai, phep, Identifier.fromNamespaceAndPath("the-darkness", "raid2_phuoc_" + khoa));
	}

	@Override public void dangKy() {
		MoRaid.NGHE.add(this);
		LopDon.them("raid2.phuoc", LuatDon.CO_CHE, Phuoc::he);
		ChieuVai.HE_HOI.add(p -> cua(p) instanceof Nguoi n ? PhuocLuat.hoi(n.co, mau(p)) : 1);
		NguyenLieu.HE_SO.add(p -> cua(p) instanceof Nguoi n ? PhuocLuat.loc(n.co) : 1);
		Nhip2.BI_DANH.add(Phuoc::biDanh);
		Nhip2.RA.add(p -> {
			MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
			if (t != null && PhuocLuat.cua(t, p.getUUID()) instanceof Nguoi n) n.quen();
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, s, goc, nhan, chan) -> {
			if (!chan || !(e instanceof ServerPlayer p) || !(s.getEntity() instanceof LivingEntity ke)) return;
			try {
				traDon(p, ke);
			} catch (RuntimeException x) {
				Khoi2.LOG.error("[Phuoc] tra don khien loi", x);
			}
		});
		ManHinh.dangKy(MAN, Phuoc::bam, Phuoc::ve);
		LenhChoi.dang("phuoc", (p, a) -> ManHinh.mo(p, MAN), () -> Bat.co("raid2"));
	}

	// ---------- Theo trận ----------
	@Override public void nghi(MoRaid.Tran t, int dot) {
		if (!Bat.co("raid2")) return;
		List<ServerPlayer> ds = t.nguoi();
		JsonObject cc = Kho2.mot("coche", "phuoc_giua_dot");
		int giay = cc != null && cc.get("so") instanceof JsonObject so ? Json2.nguyen(so, "cho_giay", 20) : 20;
		Map<UUID, ServerPlayer> theo = ds.stream().collect(Collectors.toMap(ServerPlayer::getUUID, p -> p));
		PhuocLuat.moi(t, dot, theo.keySet(), PhuocLuat.kho(Kho2.tatCa("raid").values()), giay * 20, u -> !Noi.vai.vai(theo.get(u)).isEmpty(), R);
		for (ServerPlayer p : ds) {
			Chu.chat(p, "Chọn một phước cho riêng bạn trong " + giay + " giây. Gõ /phuoc để mở lại bảng chọn.", ChatFormatting.GOLD);
			moMan(p);
			tieng(p, SoundEvents.ENCHANTMENT_TABLE_USE);
		}
	}

	@Override public boolean nghiXong(MoRaid.Tran t) {
		return PhuocLuat.xong(t, t.nguoi().stream().map(ServerPlayer::getUUID).toList());
	}

	@Override public void moDot(MoRaid.Tran t, int dot) {
		PhuocLuat.troi(t, Integer.MAX_VALUE, R).forEach((u, m) -> bao(t, u, m));
	}

	@Override public void nhip(MoRaid.Tran t, int tuoi) {
		PhuocLuat.troi(t, BUOC, R).forEach((u, m) -> bao(t, u, m));
		for (Map.Entry<UUID, Nguoi> e : PhuocLuat.so(t).entrySet()) {
			ServerPlayer p = nguoi(t, e.getKey());
			if (p == null) continue;
			Nguoi n = e.getValue();
			boolean trong = trongSan(t, p);
			if (trong && p.isAlive()) n.boMang = false;
			boolean coTac = trong && Bat.co("raid2"); // tắt giữa chừng thì gỡ chỉ số, thôi tụ lá chắn
			datChiSo(p, coTac ? n.co : List.of());
			if (coTac) xemQuanh(t, p, n);
		}
	}

	@Override public void nguoiChet(MoRaid.Tran t, ServerPlayer p) {
		PhuocLuat.so(t).computeIfAbsent(p.getUUID(), k -> new Nguoi()).boMang = true;
	}

	@Override public void don(MoRaid.Tran t) {
		for (UUID u : PhuocLuat.so(t).keySet()) if (nguoi(t, u) instanceof ServerPlayer p) datChiSo(p, List.of());
		t.nho().remove(PhuocLuat.NGAN);
	}

	@Override public void quaiHa(MoRaid.Tran t, LivingEntity m, @Nullable ServerPlayer p) {
		if (p == null || Guc.dangGuc(p) || !(cua(p) instanceof Nguoi n)) return;
		if (m.getLastDamageSource() instanceof DamageSource s && s.getEntity() != p) return; // "tự tay": thú hạ hộ thì không hồi
		float hoi = (float) PhuocLuat.cong(n.co, "mau_hoi");
		if (hoi > 0) p.heal(hoi);
	}

	/** Cập nhật điều phước cần biết về xung quanh, rồi tụ lá chắn cho người đứng yên. */
	private static void xemQuanh(MoRaid.Tran t, ServerPlayer p, Nguoi n) {
		double tam = 0;
		for (Muc m : n.co) tam = Math.max(tam, m.so("tam", 0));
		n.coNga = n.coBan = false;
		for (UUID u : t.doi()) {
			if (u.equals(p.getUUID()) || !(nguoi(t, u) instanceof ServerPlayer q)) continue;
			boolean trong = trongSan(t, q);
			boolean daChet = PhuocLuat.cua(t, u) instanceof Nguoi b && b.boMang;
			if (PhuocLuat.nga(q.isAlive(), Guc.dangGuc(q), trong, daChet)) n.coNga = true;
			else if (trong && q.distanceTo(p) <= tam) n.coBan = true;
		}
		boolean yen = (p.getX() - n.x) * (p.getX() - n.x) + (p.getZ() - n.z) * (p.getZ() - n.z) < 0.05 && !Guc.dangGuc(p);
		n.x = p.getX();
		n.z = p.getZ();
		n.dungYen = yen ? n.dungYen + BUOC : 0;
		for (Muc m : n.co) {
			if (!m.luat().equals("khien_dung") || n.dungYen < m.so("giay", 3) * 20 || Nhip2.tick() < n.khienLuc) continue;
			n.khienLuc = Nhip2.tick() + (int) (m.so("hoi", 12) * 20);
			p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, (int) (m.so("lau", 10) * 20), (int) m.so("bac", 0)));
			Chu.nhanh(p, "Đứng vững đủ lâu, lá chắn đã tụ.", ChatFormatting.YELLOW);
			tieng(p, SoundEvents.BEACON_POWER_SELECT);
		}
	}

	private static void datChiSo(ServerPlayer p, List<Muc> co) {
		for (ChiSo c : chiSo()) {
			AttributeInstance a = p.getAttribute(c.loai);
			if (a == null) continue;
			double v = PhuocLuat.CHI_SO_NHAN.contains(c.khoa) ? PhuocLuat.nhan(co, c.khoa) - 1 : PhuocLuat.cong(co, c.khoa);
			AttributeModifier cu = a.getModifier(c.ma);
			if (Math.abs(v) < 1e-6) {
				if (cu != null) a.removeModifier(c.ma);
			} else if (cu == null || Math.abs(cu.amount() - v) > 1e-6) a.addOrUpdateTransientModifier(new AttributeModifier(c.ma, v, c.phep));
		}
		if (p.isAlive() && p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
	}

	// ---------- Trong lúc đánh ----------
	/** Gọi đúng một lần cho mỗi đòn, kể cả đòn kết liễu, nên đòn thường được đếm ở đây sau khi đã tính hệ số theo sổ cũ. */
	private static double he(LopDon.Don d) {
		ServerPlayer p = d.nguoi();
		if (!(cua(p) instanceof Nguoi n) || n.co.isEmpty()) return 1;
		LivingEntity k = d.doi();
		boolean cung = k.getUUID().equals(n.mucTieu);
		// đòn của thú và gai giáp không phải đòn mình vung: không đếm, không ăn hay làm mất chuỗi
		boolean tay = d.nguon().getEntity() == p && !d.nguon().is(DamageTypes.THORNS);
		Tinh t = new Tinh(mau(p), mau(k), p.distanceTo(k), !p.onGround() && p.fallDistance > 0, p.isSprinting(), p.isCrouching(),
			n.coNga, n.coBan, tay && cung ? n.chuoi : 0, tay && n.mucTieu != null && !cung && !PhuocLuat.laQuet(n, k.getUUID(), Nhip2.tick()));
		if (!d.nguoiDanh()) {
			n.mauTruoc = p.getHealth() + p.getAbsorptionAmount(); // lớp đòn chạy trước khi máu bị trừ
			return PhuocLuat.chiu(n.co, t);
		}
		double v = PhuocLuat.gay(n.co, t);
		if (tay && !d.tuChieu() && PhuocLuat.ghiDon(n, k.getUUID(), Nhip2.tick())) noLan(p, n, k);
		return v;
	}

	private static void noLan(ServerPlayer p, Nguoi n, LivingEntity tam) {
		for (Muc m : n.co) {
			if (!m.luat().equals("no_lan") || !PhuocLuat.dungNhip(n.soDon, m.so("moi", 5))) continue;
			double dame = GayDon.goc(p) * m.so("he", 0.5), banKinh = Math.min(8, m.so("ban_kinh", 3));
			Nhip2.sau(1, () -> no(p, tam, dame, banKinh)); // đòn chính đang được tính, nổ ở nhịp sau
		}
	}

	private static void no(ServerPlayer p, LivingEntity tam, double dame, double r) {
		if (p.hasDisconnected() || !(tam.level() instanceof ServerLevel w)) return;
		List<LivingEntity> ds = w.getEntitiesOfClass(LivingEntity.class, tam.getBoundingBox().inflate(r), x -> x != tam && GayDon.duoc(p, x));
		w.sendParticles(ParticleTypes.EXPLOSION, tam.getX(), tam.getY(0.5), tam.getZ(), 3, r / 3, 0.3, r / 3, 0);
		w.playSound(null, tam.getX(), tam.getY(), tam.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1, 0.6f);
		for (LivingEntity x : ds) GayDon.don(p, x, dame);
	}

	private static void biDanh(ServerPlayer p, LivingEntity ke, DamageSource s, float st) {
		if (!(cua(p) instanceof Nguoi n)) return;
		// st là số trước giáp; mô tả hứa theo tim mất thật nên so máu trước và sau đòn
		double mat = PhuocLuat.mat(n.mauTruoc, p.getHealth() + p.getAbsorptionAmount());
		n.mauTruoc = -1;
		if (Guc.dangGuc(p)) return;
		for (Muc m : n.co) {
			if (!m.luat().equals("day_lui") || mat < m.so("nguong", 4) || Nhip2.tick() < n.dayLuc) continue;
			n.dayLuc = Nhip2.tick() + (int) (m.so("hoi", 6) * 20);
			ServerLevel w = (ServerLevel) p.level();
			for (LivingEntity x : w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(Math.min(8, m.so("ban_kinh", 4))), x -> GayDon.duoc(p, x))) {
				double dx = x.getX() - p.getX(), dz = x.getZ() - p.getZ(), dai = Math.max(0.1, Math.hypot(dx, dz));
				x.push(dx / dai * 0.9, 0.35, dz / dai * 0.9);
				x.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, (int) (m.so("cham", 3) * 20), 1), p);
			}
			w.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY(0.3), p.getZ(), 20, 1.5, 0.2, 1.5, 0.05);
			tieng(p, SoundEvents.PLAYER_ATTACK_SWEEP);
		}
	}

	private static void traDon(ServerPlayer p, LivingEntity ke) {
		if (!(cua(p) instanceof Nguoi n) || Guc.dangGuc(p)) return;
		for (Muc m : n.co) {
			if (!m.luat().equals("tra_khien") || Nhip2.tick() < n.traLuc) continue;
			n.traLuc = Nhip2.tick() + (int) (m.so("nhip", 1) * 20);
			double dame = GayDon.goc(p) * m.so("he", 1);
			Nhip2.sau(1, () -> { // đợi đòn đang đỡ xử lý xong
				if (p.hasDisconnected() || !ke.isAlive() || !(ke.level() instanceof ServerLevel w) || !GayDon.don(p, ke, dame)) return;
				w.sendParticles(ParticleTypes.CRIT, ke.getX(), ke.getY(0.6), ke.getZ(), 12, 0.3, 0.3, 0.3, 0.2);
				tieng(p, SoundEvents.SHIELD_BLOCK.value());
			});
		}
	}

	// ---------- Chọn ----------
	private static void bam(ServerPlayer p, String nut) {
		String[] x = nut.split(":");
		MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
		Muc m = null;
		if (Bat.co("raid2") && t != null && PhuocLuat.cua(t, p.getUUID()) instanceof Nguoi n && x.length == 3 && x[0].equals("chon")) {
			try {
				m = PhuocLuat.chon(n, Integer.parseInt(x[1]), Integer.parseInt(x[2]));
			} catch (NumberFormatException e) {
				Khoi2.LOG.warn("[Phuoc] nut la {}", nut);
			}
			if (m != null) datChiSo(p, trongSan(t, p) ? n.co : List.of());
		}
		if (m == null) Chu.nhanh(p, "Lượt chọn này đã qua rồi.", ChatFormatting.YELLOW);
		else {
			Chu.chat(p, "Bạn nhận phước " + m.ten() + ". " + m.moTa(), ChatFormatting.GREEN);
			tieng(p, SoundEvents.NOTE_BLOCK_CHIME.value());
			moMan(p);
		}
	}

	private static void bao(MoRaid.Tran t, UUID u, Muc m) {
		if (!(nguoi(t, u) instanceof ServerPlayer p)) return;
		Chu.chat(p, "Hết giờ chọn, trời bốc cho bạn: " + m.ten() + ". " + m.moTa(), ChatFormatting.YELLOW);
		if (trongSan(t, p) && PhuocLuat.cua(t, u) instanceof Nguoi n) datChiSo(p, n.co);
	}

	private static void moMan(ServerPlayer p) {
		if (p.connection != null) ManHinh.mo(p, MAN);
	}

	private static Man ve(ServerPlayer p) {
		Man man = new Man(MAN, "Phước giữa đợt");
		MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
		Nguoi n = t == null ? null : PhuocLuat.cua(t, p.getUUID());
		if (n == null) return man.them(Khoi.dong("Bạn chưa có phước nào. Phước được chọn giữa hai đợt raid."));
		if (!n.moi.isEmpty()) {
			man.them(Khoi.dong("Chọn một, giữ tới hết trận. Còn " + Math.max(1, n.conCho / 20) + " giây, quá giờ thì trời bốc giúp.").mau("gold"));
			for (int i = 0; i < n.moi.size(); i++) man.them(Khoi.the(n.moi.get(i).ten() + ": " + n.moi.get(i).moTa()).nut("chon:" + n.dot + ":" + i, "Lấy"));
		}
		if (!n.co.isEmpty()) man.them(Khoi.dong("Đang giữ:").mau("aqua"));
		for (Muc m : n.co.stream().distinct().toList()) {
			long lan = n.co.stream().filter(m::equals).count();
			man.them(Khoi.muc(m.ten() + (lan > 1 ? " (chồng " + lan + " lần)" : "") + ": " + m.moTa()));
		}
		return man;
	}

	// ---------- Đồ dùng ----------
	/** Sổ phước của người này khi phước đang có tác dụng: công tắc bật và đang đứng trong sân của trận. */
	private static @Nullable Nguoi cua(ServerPlayer p) {
		MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
		return t != null && Bat.co("raid2") && trongSan(t, p) ? PhuocLuat.cua(t, p.getUUID()) : null;
	}

	private static boolean trongSan(MoRaid.Tran t, ServerPlayer p) {
		return p.level() == t.w() && Math.hypot(p.getX() - t.san().tam().x, p.getZ() - t.san().tam().z) <= TAM_SAN;
	}

	private static @Nullable ServerPlayer nguoi(MoRaid.Tran t, UUID u) {
		ServerLevel w = t.w();
		return w == null ? null : w.getServer().getPlayerList().getPlayer(u);
	}

	private static double mau(LivingEntity e) {
		return e.getMaxHealth() > 0 ? e.getHealth() / e.getMaxHealth() : 1;
	}

	private static void tieng(ServerPlayer p, SoundEvent t) {
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), t, SoundSource.PLAYERS, 0.8f, 1);
	}
}
