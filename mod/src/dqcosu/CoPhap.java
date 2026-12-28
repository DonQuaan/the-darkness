package dqcosu;

import dqchung.CongTac;
import dqchung.DungMay;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.SoVung;
import dqchung.TreoMay;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Lãnh thổ, chọn luật, tám tác dụng. */
final class CoPhap {
	private static final Map<String, List<String>> LUAT = Map.of("thoda", List.of("tamvoi", "khom"), "duongxa", List.of("buoc", "roi"),
		"demtrang", List.of("lang", "sang"), "chuong", List.of("canh", "do"));
	/** Đủ chừng này vụ khép của một nước thì chạy cả hai luật, bán kính lớn. */
	private static final int VU_CA_HAI = 3;
	/** Nhìn đêm: dài 15 giây, nối khi còn từ 12 giây trở xuống (dưới 10 giây thì màn hình bắt đầu nháy). */
	private static final int DAI_SANG = 300, NOI_SANG = 240;
	private static final int TAM_CHUONG = 16, NGHI_CHUONG = 40, NGHI_CON = 600;
	private static final int TAM_DO = 1500, YEN_DO = 60, NGHI_DO = 1200;

	/** Cửa sang L3 (Chuông Dò hỏi hố còn lớp), bài thử tráo. */
	static ToIntFunction<SoSu.DiTich> lopCon = HoKhai::lopCon;
	/** Đồng hồ tính bằng tick, tiếng chuông, dòng chỉ hướng; bài thử tráo. */
	static LongSupplier gio = () -> DqCoSu.may == null ? 0 : DqCoSu.may.getTickCount();
	static BiConsumer<ServerPlayer, Mob> chuong = CoPhap::keu;
	static BiConsumer<ServerPlayer, Component> gui = ServerPlayer::sendOverlayMessage;

	private record Yen(Vec3 cho, long tu) {}

	/** Công tắc cosu.phap ở lần khai gần nhất. */
	private static boolean dangPhap;
	private static final Set<UUID> DA_SANG = new HashSet<>();
	private static final Map<UUID, Long> CHUONG_LAI = new HashMap<>(), DO_LAI = new HashMap<>();
	private static final Map<UUID, Map<UUID, Long>> CON_DA_KEU = new HashMap<>();
	private static final Map<UUID, Yen> YEN = new HashMap<>();

	private CoPhap() {}

	static void dangKy() {
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> xoaTrangThai());
	}

	/** Mốc ở đây tính theo số tick của server đang chạy: sang thế giới khác trong cùng phiên game thì phải bỏ hết. */
	static void xoaTrangThai() {
		dangPhap = false;
		DA_SANG.clear();
		xoaNhip();
	}

	private static void xoaNhip() {
		CHUONG_LAI.clear();
		DO_LAI.clear();
		CON_DA_KEU.clear();
		YEN.clear();
	}

	/** null = được. */
	static @Nullable String chon(ServerPlayer p, String nuoc, String luat) {
		if (!CongTac.bat("cosu.phap")) return "Cổ Pháp đang tắt.";
		if (SoSu.so.ngung) return "Sổ Cổ Sử đang hỏng, hệ đang ngưng.";
		if (Guc.dangGuc(p)) return Guc.CHUA_DUNG;
		if (p.isCreative() || p.isSpectator()) return "Chế độ này không chọn luật được.";
		if (!LUAT.getOrDefault(nuoc, List.of()).contains(luat)) return "Không có luật đó.";
		List<SoSu.Vu> xong = daKhep(nuoc);
		if (xong.stream().noneMatch(v -> v.cong.contains(p.getUUID()))) return "Bạn chưa có công ở vụ đã khép nào của nước này.";
		if (xong.size() >= VU_CA_HAI) return "Nước này đang chạy cả hai luật.";
		SoSu.LuatNuoc l = SoSu.so.luat.get(nuoc);
		if (l != null && l.chon != null) {
			if (l.chon.equals(luat)) return "Luật này đang chạy.";
			long con = l.doiPhut + CauHinh.doiLuatPhut - SoSu.so.phut;
			if (con > 0) return "Còn " + con + " phút nữa mới đổi được.";
			if (!HoSo.truTanTinh(p, CauHinh.giaDoiLuat)) return "Cần " + CauHinh.giaDoiLuat + " Tàn Tinh.";
		} else {
			l = new SoSu.LuatNuoc();
			SoSu.so.luat.put(nuoc, l);
		}
		l.chon = luat;
		l.doiPhut = SoSu.so.phut;
		SoSu.luu();
		khaiLai();
		String ten = KichBan.chung().nuoc().stream().filter(n -> n.ma().equals(nuoc)).map(n -> n.ten() + " · " + n.luat().get(luat).ten()).findFirst().orElse(nuoc);
		DqCoSu.loa.accept(Component.literal(p.getGameProfile().name() + " đổi Cổ Pháp: " + ten + "."));
		return null;
	}

	private static SoSu.@Nullable DiTich noiChinh(SoSu.Vu v) {
		return SoSu.so.di.get(v.noi.get("A"));
	}

	private static List<SoSu.Vu> daKhep(String nuoc) {
		return SoSu.so.vu.stream().filter(v -> {
			SoSu.DiTich d = v.tt == SoSu.TrangThai.XONG ? noiChinh(v) : null;
			return d != null && nuoc.equals(d.nuoc);
		}).toList();
	}

	static void khaiLai() {
		dangPhap = CongTac.bat("cosu.phap");
		if (!dangPhap) xoaNhip();
		List<SoVung.Vung> ds = new ArrayList<>();
		if (CongTac.bat("cosu") && dangPhap && !SoSu.so.ngung) {
			for (var e : LUAT.entrySet()) {
				List<SoSu.Vu> xong = daKhep(e.getKey());
				if (xong.isEmpty()) continue;
				boolean caHai = xong.size() >= VU_CA_HAI;
				SoSu.LuatNuoc l = SoSu.so.luat.get(e.getKey());
				Map<SoVung.Loai, Double> luat = new EnumMap<>(SoVung.Loai.class);
				for (String ma : e.getValue()) {
					if (caHai || l != null && ma.equals(l.chon)) them(luat, ma);
				}
				if (luat.isEmpty()) continue;
				for (SoSu.Vu v : xong) {
					SoSu.DiTich d = noiChinh(v);
					ds.add(new SoVung.Vung(Level.OVERWORLD.identifier().toString(), d.mx, d.mz, caHai ? CauHinh.banKinhDat3 : CauHinh.banKinhDat, luat));
				}
			}
		}
		SoVung.khai("cosu", ds);
	}

	private static void them(Map<SoVung.Loai, Double> m, String ma) {
		switch (ma) {
			case "tamvoi" -> m.put(SoVung.Loai.TAM_VOI, 2.0);
			case "khom" -> m.put(SoVung.Loai.KHOM, 0.3);
			case "buoc" -> m.put(SoVung.Loai.BUOC, 0.5);
			case "roi" -> m.put(SoVung.Loai.ROI, 5.0);
			case "lang" -> m.put(SoVung.Loai.LANG, 1.0);
			case "sang" -> m.put(SoVung.Loai.SANG, 1.0);
			case "canh" -> m.put(SoVung.Loai.CANH, 1.0);
			case "do" -> m.put(SoVung.Loai.DO, 1.0);
			default -> throw new IllegalStateException("luat la: " + ma);
		}
	}

	/** Mỗi giây cho từng người khi cosu bật (cosu.phap có thể đang tắt: tự gỡ). */
	static void moiGiay(ServerPlayer p) {
		if (CongTac.bat("cosu.phap") != dangPhap) khaiLai();
		boolean bat = CongTac.bat("cosu") && CongTac.bat("cosu.phap") && !SoSu.so.ngung;
		String chieu = p.level().dimension().identifier().toString();
		Map<SoVung.Loai, Double> m = new EnumMap<>(SoVung.Loai.class);
		for (SoVung.Loai l : SoVung.Loai.values()) m.put(l, bat ? SoVung.manh(chieu, p.getX(), p.getZ(), l) : 0);
		dat(p, Attributes.BLOCK_INTERACTION_RANGE, "tamvoi", m.get(SoVung.Loai.TAM_VOI));
		dat(p, Attributes.SNEAKING_SPEED, "khom", m.get(SoVung.Loai.KHOM));
		dat(p, Attributes.STEP_HEIGHT, "buoc", m.get(SoVung.Loai.BUOC));
		dat(p, Attributes.MOVEMENT_EFFICIENCY, "buoc", m.get(SoVung.Loai.BUOC) > 0 ? 1 : 0);
		dat(p, Attributes.SAFE_FALL_DISTANCE, "roi", m.get(SoVung.Loai.ROI));
		if (m.get(SoVung.Loai.SANG) > 0) sang(p);
		else tatSang(p);
		if (m.get(SoVung.Loai.CANH) > 0) canh(p);
		if (m.get(SoVung.Loai.DO) > 0) chuongDo(p);
		else YEN.remove(p.getUUID());
	}

	static void go(ServerPlayer p) {
		dat(p, Attributes.BLOCK_INTERACTION_RANGE, "tamvoi", 0);
		dat(p, Attributes.SNEAKING_SPEED, "khom", 0);
		dat(p, Attributes.STEP_HEIGHT, "buoc", 0);
		dat(p, Attributes.MOVEMENT_EFFICIENCY, "buoc", 0);
		dat(p, Attributes.SAFE_FALL_DISTANCE, "roi", 0);
		tatSang(p);
		YEN.remove(p.getUUID());
		CON_DA_KEU.remove(p.getUUID());
	}

	/** Modifier tạm: không lưu vào tệp người chơi. muc = 0 là gỡ. */
	private static void dat(ServerPlayer p, Holder<Attribute> thuocTinh, String luat, double muc) {
		AttributeInstance a = p.getAttribute(thuocTinh);
		if (a == null) return;
		Identifier ma = Identifier.fromNamespaceAndPath("the-darkness", "cosu/" + luat);
		AttributeModifier cu = a.getModifier(ma);
		if (muc <= 0) {
			if (cu != null) a.removeModifier(ma);
		} else if (cu == null || cu.amount() != muc) a.addOrUpdateTransientModifier(new AttributeModifier(ma, muc, AttributeModifier.Operation.ADD_VALUE));
	}

	/**
	 * Hiệu ứng của Đêm Sáng: không ambient (HieuUngGiap gỡ loại ambient mỗi giây), không hạt, không biểu tượng.
	 * Thuốc hiện biểu tượng, đồ giáp là ambient, nên không lẫn.
	 */
	private static boolean cuaMinh(MobEffectInstance e) {
		return !e.isAmbient() && !e.isVisible() && !e.showIcon() && !e.isInfiniteDuration() && e.getAmplifier() == 0 && e.getDuration() <= DAI_SANG;
	}

	private static void sang(ServerPlayer p) {
		MobEffectInstance e = p.getEffect(MobEffects.NIGHT_VISION);
		// của người khác thì chỉ nối khi còn dưới 1 giây, để không có khoảng tối
		boolean can = e == null || (cuaMinh(e) ? e.getDuration() <= NOI_SANG : !e.isInfiniteDuration() && e.getDuration() <= 20);
		if (!can) return;
		p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, DAI_SANG, 0, false, false, false));
		DA_SANG.add(p.getUUID());
	}

	/** Chỉ gỡ hiệu ứng chính hệ này đã đặt; sót lại sau khi khởi động lại thì tự hết trong 15 giây. */
	private static void tatSang(ServerPlayer p) {
		if (!DA_SANG.remove(p.getUUID())) return;
		MobEffectInstance e = p.getEffect(MobEffects.NIGHT_VISION);
		if (e != null && cuaMinh(e)) p.removeEffect(MobEffects.NIGHT_VISION);
	}

	private static void canh(ServerPlayer p) {
		if (p.isSpectator() || !p.isAlive() || TreoMay.dangTreo(p) || DungMay.itQuai(p) || DungMay.canQuai(p)) return;
		long nay = gio.getAsLong();
		if (nay < CHUONG_LAI.getOrDefault(p.getUUID(), Long.MIN_VALUE)) return;
		Map<UUID, Long> da = CON_DA_KEU.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
		da.values().removeIf(lai -> lai <= nay);
		double goc = Math.toRadians(p.getYRot());
		double nhinX = -Math.sin(goc), nhinZ = Math.cos(goc);
		Mob gan = null;
		for (Mob q : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(TAM_CHUONG),
			q -> q instanceof Enemy && q.isAlive() && q.distanceToSqr(p) <= TAM_CHUONG * TAM_CHUONG)) {
			if (da.containsKey(q.getUUID()) || (q.getX() - p.getX()) * nhinX + (q.getZ() - p.getZ()) * nhinZ >= 0) continue;
			if (gan == null || q.distanceToSqr(p) < gan.distanceToSqr(p)) gan = q;
		}
		if (gan == null) return;
		CHUONG_LAI.put(p.getUUID(), nay + NGHI_CHUONG);
		da.put(gan.getUUID(), nay + NGHI_CON);
		chuong.accept(p, gan);
	}

	/** Tiếng phát từ phía con quái, chỉ người này nghe. */
	private static void keu(ServerPlayer p, Mob q) {
		p.connection.send(new ClientboundSoundPacket(SoundEvents.NOTE_BLOCK_CHIME, SoundSource.PLAYERS, q.getX(), q.getY(), q.getZ(), 1.2F, 0.7F, p.getRandom().nextLong()));
	}

	private static void chuongDo(ServerPlayer p) {
		UUID u = p.getUUID();
		if (!p.isShiftKeyDown() || p.isSpectator() || p.level().dimension() != Level.OVERWORLD) {
			YEN.remove(u);
			return;
		}
		long nay = gio.getAsLong();
		Yen y = YEN.get(u);
		if (y == null || y.cho().distanceToSqr(p.position()) > 0.01) {
			YEN.put(u, new Yen(p.position(), nay));
			return;
		}
		if (nay - y.tu() < YEN_DO || nay < DO_LAI.getOrDefault(u, Long.MIN_VALUE)) return;
		double gan = (double) TAM_DO * TAM_DO;
		double[] toi = null;
		for (SoSu.DiTich d : SoSu.so.di.values()) {
			double x = d.hoKhai != null ? d.hoKhai.getX() : d.mx, z = d.hoKhai != null ? d.hoKhai.getZ() : d.mz;
			double dx = x - p.getX(), dz = z - p.getZ(), xa = dx * dx + dz * dz;
			if (xa > gan || lopCon.applyAsInt(d) <= 0) continue;
			gan = xa;
			toi = new double[] {dx, dz};
		}
		if (toi == null) return;
		DO_LAI.put(u, nay + NGHI_DO);
		gui.accept(p, Component.literal("Chuông Dò: còn hố khai ở hướng " + DqCoSu.huong(toi[0], toi[1]) + "."));
	}
}
