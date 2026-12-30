package dq2raid;

import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.He;
import dq2nen.Khoi2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.SuatQuai;
import dq2raid.MoRaid.Diem;
import dq2raid.MoRaid.Dot;
import dq2raid.MoRaid.KetQua;
import dqchung.Guc;
import dqchung.SuKien;
import dqchung.SuatTai;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Một trận raid trong sân riêng: nối MayTrang với game, thả quái, gọi trùm, ghi công. Mở và dọn do DqRaid2 lo. */
final class TranRaid implements MoRaid.Tran, MayTrang.Ngoai, MayTrang.Khung {
	/** Thẻ của quái trận này. Không dùng tiền tố dqraid: raid cũ xoá mọi con mang thẻ ấy mà không có trong sổ của nó. */
	static final String THE = "dq2raid";
	static final int BUOC = 10;
	/** Sân rộng 89 khối, góc xa tâm nhất chưa tới 48. */
	private static final double TAM_SAN = 64;
	private static final Identifier MAU = Identifier.fromNamespaceAndPath("the-darkness", "raid2_mau");

	private record Con(Mob m, double st) {}

	final MinecraftServer s;
	final MayTrang may;
	final MoRaid.DeBai de;
	final @Nullable UUID nguoiGoi;
	SuatTai.@Nullable The suat;
	/** Danh sách đồng ý đi; null khi còn đang mời. */
	@Nullable List<UUID> diVao;
	private final UUID id;
	private final Noi.San san;
	private final int tang;
	private final Set<UUID> doi = new LinkedHashSet<>();
	private final List<String> khe = new ArrayList<>();
	private final Map<String, Object> nho = new HashMap<>();
	private final Map<UUID, Diem> diem = new HashMap<>();
	private final Map<UUID, Con> quai = new HashMap<>();
	private final Set<UUID> dangGuc = new HashSet<>();
	private final ArrayDeque<String> hang = new ArrayDeque<>();
	private final ServerBossEvent thanh = new ServerBossEvent(UUID.randomUUID(), Chu.hien("Raid", ChatFormatting.GOLD), BossBarColor.RED, BossBarOverlay.PROGRESS);
	private double heMau = 1;
	private double heSt = 1;
	private int tuoi;
	private int daTha;
	private int truot;
	private int lucTop;
	private int boQua;
	private String trumCho = "";
	private int trumLuc;
	private int trumThu;
	private int trumLuot;
	private boolean coTrum;
	private boolean trumSong;
	private boolean trumNga;
	private boolean dangTha;
	private boolean daDon;
	/** Máy chủ đang tắt: lời cuối trận không hẹn đưa về sau 15 giây. */
	private boolean tatMay;
	private @Nullable KetQua kq;

	TranRaid(MinecraftServer s, UUID id, Noi.San san, MoRaid.DeBai de, int tang, @Nullable UUID nguoiGoi) {
		this.s = s;
		this.id = id;
		this.san = san;
		this.de = de;
		this.tang = tang;
		this.nguoiGoi = nguoiGoi;
		this.may = new MayTrang(de.soDot(), this);
	}

	// ---------- MoRaid.Tran ----------
	@Override public UUID id() { return id; }

	@Override public ServerLevel w() { return san.w(); }

	@Override public Noi.San san() { return san; }

	@Override public Set<UUID> doi() { return doi; }

	@Override public int dot() { return Math.max(1, may.dot()); }

	@Override public int soDot() { return may.soDot(); }

	@Override public int tang() { return tang; }

	@Override public String chienDich() { return de.chienDich(); }

	@Override public String he() { return de.he(); }

	@Override public List<String> khe() { return khe; }

	@Override public int conSong() { return quai.size(); }

	@Override public Map<String, Object> nho() { return nho; }

	@Override public Diem diem(UUID ai) { return diem.computeIfAbsent(ai, k -> new Diem()); }

	@Override public List<ServerPlayer> nguoi() {
		List<ServerPlayer> ra = new ArrayList<>();
		for (UUID u : doi) if (s.getPlayerList().getPlayer(u) instanceof ServerPlayer p && p.isAlive() && !p.isSpectator() && trongSan(p)) ra.add(p);
		return ra;
	}

	@Override public void nhanHe(double mau, double satThuong) {
		heMau = MayTrang.nhanHe(heMau, mau);
		heSt = MayTrang.nhanHe(heSt, satThuong);
	}

	@Override public void dung(KetQua kq, String lyDo) {
		if (!daDon) may.dung(kq, lyDo);
	}

	@Override public void boHangCho() {
		hang.clear();
		boQua = 0; // đợt đã phân xử: loài gọi hụt trước đó không còn là cớ cho cả trận rút
	}

	// ---------- MayTrang.Khung ----------
	@Override public boolean conTrongSan(UUID ai) {
		return s.getPlayerList().getPlayer(ai) instanceof ServerPlayer p && trongSan(p);
	}

	@Override public void tuDay(UUID ai) {
		dangGuc.remove(ai);
	}

	@Override public void bao(String chu) {
		for (ServerPlayer p : nguoi()) Chu.nhanh(p, chu, ChatFormatting.YELLOW);
	}

	@Override public @Nullable Mob tha(String maQuai, int cua) {
		if (daDon || !may.dangChoi() || SuatQuai.con(id) <= 0) return null;
		Mob m = null;
		dangTha = true;
		try {
			m = Noi.quai.goi(maQuai, w(), choCua(cua), id);
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[Raid2] tha {} bi loi", maQuai, e);
		} finally {
			dangTha = false;
		}
		if (m == null || m.isRemoved()) return null;
		SuatQuai.nhan(id, m);
		nhanCon(m);
		return m;
	}

	private Vec3 choCua(int cua) {
		List<Vec3> ds = san.cua();
		if (ds.isEmpty()) return san.tam();
		return ds.get(cua >= 0 && cua < ds.size() ? cua : w().getRandom().nextInt(ds.size()));
	}

	// ---------- Nhịp ----------
	/** Mỗi BUOC tick. */
	void nhip() {
		tuoi += BUOC;
		if (!Bat.co("raid2")) dung(KetQua.RUT, "Raid vừa được tắt, cả đội rút về.");
		else if (s.overworld().getDifficulty() == Difficulty.PEACEFUL) dung(KetQua.RUT, may.dangChoi()
			? "Thế giới vừa chuyển sang Yên bình, trận dừng ở đây và cả đội giữ phần." : "Thế giới vừa chuyển sang Yên bình nên trận này bỏ.");
		may.nhip(BUOC);
		if (daDon || may.gd() == MayTrang.Gd.CHO) return;
		nhanNguoiTre();
		if (may.dangChoi()) {
			quai.values().removeIf(c -> c.m.isRemoved()); // biến mất mà không chết (rơi khỏi thế giới, bị dọn)
			doGuc();
			if (may.dangDanh() && soNguoi() > 0) {
				goiTrum();
				thaDan();
			}
			if (tuoi % 40 == 0) giucQuai();
		}
		MoRaid.phat(n -> n.nhip(this, tuoi));
		if (!daDon) veThanh();
	}

	/** Ai được gói mời đưa vào sau cũng thành người của trận. */
	private void nhanNguoiTre() {
		for (ServerPlayer p : w().players()) if (p.isAlive() && !p.isSpectator() && trongSan(p) && doi.add(p.getUUID())) DqRaid2.ghiSo(this);
	}

	private void thaDan() {
		int cho = MayTrang.songCungLuc(soNguoi()) - conSong();
		if (suat != null && !suat.duocChay()) return;
		for (int i = 0; i < 2 && i < cho && !hang.isEmpty(); i++) {
			if (SuatQuai.con(id) <= 0 || !MayTrang.duocTha(daTha, tuoi - lucTop, conSong())) return;
			if (tha(hang.peek(), MayTrang.cuaThu(may.dot(), daTha, truot, san.cua().size())) instanceof Mob m) {
				if (daTha % MayTrang.TOP == 0) baoCua(m.position());
				hang.poll();
				daTha++;
				truot = 0;
				lucTop = tuoi;
			} else {
				if (++truot >= 4) { // loài này không gọi được: bỏ, để đợt không kẹt ở đó
					Khoi2.LOG.warn("[Raid2] bo loai {} vi khong goi duoc", hang.poll());
					boQua++;
					truot = 0;
				}
				return;
			}
		}
	}

	/** Tốp mới ra: tiếng cửa và khói ngay chỗ ấy để người chơi quay về đúng phía. */
	private void baoCua(Vec3 cho) {
		w().playSound(null, cho.x, cho.y, cho.z, SoundEvents.IRON_DOOR_OPEN, SoundSource.HOSTILE, 4, 0.6f);
		w().sendParticles(ParticleTypes.LARGE_SMOKE, cho.x, cho.y + 1, cho.z, 30, 0.8, 0.8, 0.8, 0.02);
	}

	/** Con chưa có mục tiêu, hay đang đứng canh một người đã gục, thì nhắm người gần nhất; còn ba con cuối thì sáng viền cho dễ tìm. */
	private void giucQuai() {
		List<ServerPlayer> ds = nguoi();
		boolean cuoi = hang.isEmpty() && quai.size() <= 3 && may.dangDanh();
		for (Con c : quai.values()) {
			if (cuoi) c.m.setGlowingTag(true);
			LivingEntity nham = c.m.getTarget();
			if (nham == null || !nham.isAlive() || nham instanceof ServerPlayer x && Guc.dangGuc(x)) ds.stream().filter(p -> !p.isCreative() && !Guc.dangGuc(p)).min(Comparator.comparingDouble(c.m::distanceToSqr)).ifPresent(c.m::setTarget);
		}
	}

	private void goiTrum() {
		if (trumNga) {
			trumNga = false;
			trumSong = false;
			hang.clear();
			xoaQuai();
		}
		if (trumCho.isEmpty() || tuoi < trumLuc) return;
		trumLuc = tuoi + 20;
		if (++trumThu > 10) {
			dung(KetQua.RUT, "Trùm không ra mặt, trận dừng ở đây và cả đội giữ phần.");
			return;
		}
		if (trumThu == 6) trumCho = DqRaid2.trumThuong(trumCho);
		int luot = ++trumLuot;
		try {
			boolean ra = Noi.boss.goi(trumCho, w(), trumThu % 2 == 1 ? san.tam() : choCua(-1), heMau, heSt, id, (ha, duCong) -> {
				if (luot != trumLuot || daDon) return;
				if (ha) trumNga = true;
				else dung(soNguoi() == 0 ? KetQua.THUA : KetQua.RUT, "Trùm đã bỏ đi.");
			});
			if (!ra) return;
			trumSong = true;
			trumCho = "";
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[Raid2] goi trum {} bi loi", trumCho, e);
		}
	}

	/** Ai vừa đứng dậy mà không có lời báo ai đỡ (đỡ bằng tay) thì bạn đứng gần nhất được điểm trợ; chiêu và đồ thì báo qua MayTrang.congDo. */
	private void doGuc() {
		List<ServerPlayer> ds = nguoi();
		dangGuc.removeIf(u -> ds.stream().noneMatch(p -> p.getUUID().equals(u)));
		for (ServerPlayer p : ds) {
			if (Guc.dangGuc(p)) dangGuc.add(p.getUUID());
			else if (dangGuc.remove(p.getUUID())) ds.stream().filter(q -> q != p && q.distanceTo(p) <= 5).min(Comparator.comparingDouble(p::distanceToSqr))
				.ifPresent(q -> diem(q.getUUID()).tro += MayTrang.TRO_DO_DAY);
		}
	}

	private void veThanh() {
		int con = hang.size() + quai.size(), vang = may.conVang();
		String han = may.dangDanh() && may.conGiay() <= 120 ? ", hết giờ sau " + may.conGiay() + " giây" : "";
		thanh.setName(Chu.hien(vang > 0 ? "Sân không còn ai đứng, " + vang + " giây nữa là thua" : switch (may.gd()) {
			case DEM -> "Quân địch tới sau " + may.conGiay() + " giây";
			case NGHI -> "Nghỉ lấy sức, đợt " + (may.dot() + 1) + " sau " + may.conGiay() + " giây";
			case HET -> (kq == KetQua.THANG ? "Thắng rồi" : kq == KetQua.RUT ? "Đã rút lui" : "Thua trận") + ", về sau " + may.conGiay() + " giây";
			case TRUM -> (coTrum ? "Trận trùm" + (con > 0 ? ": còn " + con + " lính" : "") : "Đợt cuối: còn " + con + " quái") + han;
			default -> "Đợt " + may.dot() + "/" + may.soDot() + ": còn " + con + " quái" + han;
		}, ChatFormatting.GOLD));
		thanh.setProgress(may.gd() == MayTrang.Gd.DOT ? Math.clamp((float) con / Math.max(1, daTha + hang.size()), 0, 1) : 1);
		List<ServerPlayer> ds = khanGia(); // người đang xem và người chờ hồi sinh cũng cần biết trận tới đâu
		for (ServerPlayer p : List.copyOf(thanh.getPlayers())) if (!ds.contains(p)) thanh.removePlayer(p);
		if (trumSong && vang == 0 && han.isEmpty()) thanh.removeAllPlayers(); // lúc này trùm có thanh máu của nó
		else ds.forEach(thanh::addPlayer);
	}

	// ---------- MayTrang.Ngoai ----------
	@Override public boolean sanXong() { return san.xong(); }

	@Override public boolean moiXong() { return diVao != null; }

	@Override public int soNguoi() { return nguoi().size(); }

	@Override public boolean dotXong() {
		if (trumNga || trumSong || !trumCho.isEmpty() || !hang.isEmpty() || !quai.isEmpty()) return false;
		if (daTha == 0 && boQua > 0) {
			dung(KetQua.RUT, "Quân địch không tới được, trận dừng ở đây và cả đội giữ phần.");
			return false;
		}
		return MoRaid.dongY(n -> n.choXong(this, may.dot()));
	}

	@Override public boolean nghiXong() { return MoRaid.dongY(n -> n.nghiXong(this)); }

	@Override public void vaoSan() {
		for (UUID u : diVao) {
			if (!(s.getPlayerList().getPlayer(u) instanceof ServerPlayer p) || p.isSpectator()) continue;
			if (!p.isAlive() && MoRaid.vaoRa == null) continue; // gói raid-nguoi biết đợi người ấy hồi sinh rồi đưa vào sau
			doi.add(u);
			DqRaid2.dua(p, this);
		}
		DqRaid2.ghiSo(this);
		MoRaid.phat(n -> n.batDau(this));
		noi("Có 20 giây xem bốn cửa và chọn chỗ đứng.", ChatFormatting.YELLOW);
	}

	@Override public void moDot(int dot) {
		Dot d = DqRaid2.soanDot(this, dot);
		hang.clear();
		hang.addAll(d.quai());
		daTha = truot = boQua = trumThu = lucTop = 0;
		trumNga = trumSong = false;
		trumCho = d.boss() == null ? "" : d.boss();
		coTrum = !trumCho.isEmpty();
		trumLuc = tuoi + 60;
		DqRaid2.ghiSo(this);
		boolean cuoi = dot == may.soDot();
		tieuDe(coTrum ? "Trùm tới" : cuoi ? "Đợt cuối" : "Đợt " + dot, He.cua(he()).rgb());
		if (cuoi || MoRaid.soan == null) noi(coTrum ? "Đợt cuối. Hạ trùm là đám lính còn lại tan theo." : cuoi ? "Đợt cuối, không có trùm. Dọn sạch quân địch là thắng." : "Đợt " + dot + "/" + may.soDot() + ": " + hang.size() + " quái đang tới.", ChatFormatting.GOLD);
		tieng(cuoi ? SoundEvents.WITHER_SPAWN : SoundEvents.RAVAGER_ROAR, cuoi ? 0.6f : 1, 0.8f);
		MoRaid.phat(n -> n.moDot(this, dot));
	}

	@Override public void nghi(int dot) {
		noi("Xong đợt " + dot + ". Nghỉ một lát, uống thuốc và đổi chỗ đứng.", ChatFormatting.GREEN);
		tieng(SoundEvents.PLAYER_LEVELUP, 0.7f, 1.2f);
		MoRaid.phat(n -> n.nghi(this, dot));
	}

	@Override public void het(KetQua kq, String lyDo) {
		this.kq = kq;
		trumLuot++; // trùm tan từ đây không còn đổi được kết quả
		tanTrum();
		hang.clear();
		xoaQuai();
		tieuDe(kq == KetQua.THANG ? "Thắng trận" : kq == KetQua.RUT ? "Rút lui" : "Thua trận", kq == KetQua.THANG ? 0x9CCC65 : 0xFFB74D);
		noi(kq == KetQua.THANG ? "Sân đã sạch bóng địch. 15 giây nữa về lại chỗ cũ." : (cau(lyDo) + (tatMay ? " Vào lại là về chỗ cũ, không mất món nào." : " 15 giây nữa về lại chỗ cũ, không mất món nào.")).strip(), ChatFormatting.GOLD);
		tieng(kq == KetQua.THANG ? SoundEvents.PLAYER_LEVELUP : SoundEvents.BEACON_DEACTIVATE, 1, 0.8f);
		MoRaid.phat(n -> n.het(this, kq));
		baoThang(this, kq);
	}

	/**
	 * Báo cho các hệ khác (Huy hội, Yến mừng, Dự án chung, Mái Ấm) như raid cũ: chỉ khi thắng, chỉ những người có phần.
	 * Phải gọi trước don(): HuanCong nhận ra người của trận mới nhờ MoRaid.cua nên không cộng công lần hai.
	 */
	static void baoThang(MoRaid.Tran t, KetQua kq) {
		if (kq != KetQua.THANG) return;
		Set<UUID> ai = Set.copyOf(MayTrang.duPhan(t));
		if (!ai.isEmpty()) SuKien.raidThang(ai);
	}

	@Override public void huy(String lyDo) {
		Set<UUID> nghe = new LinkedHashSet<>(diVao == null ? List.of() : diVao);
		if (nguoiGoi != null) nghe.add(nguoiGoi);
		for (UUID u : nghe) if (s.getPlayerList().getPlayer(u) instanceof ServerPlayer p) Chu.chat(p, lyDo, ChatFormatting.YELLOW);
		don();
	}

	@Override public void xong() {
		for (UUID u : List.copyOf(doi)) if (s.getPlayerList().getPlayer(u) instanceof ServerPlayer p && p.level() == w()) DqRaid2.duaVe(p);
		don();
	}

	/** Máy chủ tắt giữa trận: chia phần của các đợt đã xong rồi mới dọn. */
	void tatMay() {
		tatMay = true;
		try {
			KetQua ra = MayTrang.khiTatMay(s.isDedicatedServer(), !khanGia().isEmpty());
			if (may.dangChoi()) dung(ra, ra == KetQua.RUT ? "Máy chủ tắt giữa trận, cả đội giữ phần của các đợt đã xong." : "Thế giới đóng giữa trận, tính như bỏ trận.");
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[Raid2] chia phan luc tat may bi loi", e);
		}
		don();
	}

	/** Dọn đúng một lần, từng phần độc lập: phần này lỗi thì phần sau vẫn được dọn. */
	void don() {
		if (daDon) return;
		daDon = true;
		trumLuot++;
		MoRaid.phat(n -> n.don(this));
		for (Runnable r : List.<Runnable>of(this::tanTrum, this::xoaQuai, thanh::removeAllPlayers, () -> traKhiVang(this::conNguoiChet, san::tra), () -> SuatTai.tra(suat))) {
			try {
				r.run();
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[Raid2] don tran {} vuong mot phan", id, e);
			}
		}
		nho.clear();
		DqRaid2.bo(this);
	}

	/** Game gỡ xác khỏi chiều một giây sau khi chết, nên sân không tự thấy người còn ở màn hình hồi sinh: trận phải giữ ô hộ họ. */
	private boolean conNguoiChet() {
		return !tatMay && doi.stream().anyMatch(u -> s.getPlayerList().getPlayer(u) instanceof ServerPlayer p && !p.isAlive() && p.level() == w());
	}

	/** Trả ngay khi không còn ai; còn thì mỗi giây hỏi lại, tới khi người cuối hồi sinh hoặc thoát. */
	static void traKhiVang(BooleanSupplier con, Runnable tra) {
		if (con.getAsBoolean()) Nhip2.sau(20, () -> traKhiVang(con, tra));
		else tra.run();
	}

	private void tanTrum() {
		if (trumSong) Noi.boss.tan(id);
		trumSong = trumNga = false;
		trumCho = "";
	}

	// ---------- Quái và công ----------
	/** Con vừa vào thế giới có phải của trận này không; lính do nết hay trùm gọi thêm cũng được nhận. */
	boolean nhanLa(Mob m) {
		if (daDon || !may.dangChoi() || m.level() != w() || !trongSan(m)) return false;
		nhanCon(m);
		return true;
	}

	boolean dangTha() {
		return dangTha;
	}

	private void nhanCon(Mob m) {
		if (quai.putIfAbsent(m.getUUID(), new Con(m, heSt)) != null) return;
		m.addTag(THE);
		m.setPersistenceRequired();
		var mau = m.getAttribute(Attributes.MAX_HEALTH);
		if (mau != null && heMau != 1) {
			mau.addOrReplacePermanentModifier(new AttributeModifier(MAU, heMau - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			m.setHealth(m.getMaxHealth());
		}
		var nhin = m.getAttribute(Attributes.FOLLOW_RANGE);
		if (nhin != null && nhin.getBaseValue() < 96) nhin.setBaseValue(96); // từ cửa bên này thấy được người ở cuối sân bên kia
		MoRaid.phat(n -> n.quaiSinh(this, m));
	}

	/** Con cũ hoá thành con khác (xác sống ngâm nước): giữ nguyên chỗ trong sổ. */
	void doiXac(Mob cu, Mob moi) {
		if (quai.remove(cu.getUUID()) instanceof Con c && !daDon) {
			quai.put(moi.getUUID(), new Con(moi, c.st));
			moi.addTag(THE);
			moi.setPersistenceRequired();
			SuatQuai.nhan(id, moi);
		}
	}

	void quaiChet(LivingEntity e, @Nullable ServerPlayer p) {
		if (quai.remove(e.getUUID()) == null) return;
		if (p != null && doi.contains(p.getUUID())) diem(p.getUUID()).ha++;
		MoRaid.phat(n -> n.quaiHa(this, e, p));
	}

	/** Hệ số đau của con này, 1 khi không thuộc trận. Trùm đã nhận hệ số lúc gọi nên không nhân ở đây. */
	double heDau(LivingEntity e) {
		Con c = quai.get(e.getUUID());
		return c == null ? 1 : c.st;
	}

	/** Chỉ đánh địch mới có công: thú nuôi thì không. */
	void ghiGay(ServerPlayer p, LivingEntity e, double st) {
		if (!(e instanceof Mob) || e instanceof OwnableEntity o && o.getOwnerReference() != null) return;
		if (may.dangChoi() && doi.contains(p.getUUID()) && trongSan(e)) diem(p.getUUID()).gay += Math.max(0, st);
	}

	void ghiChiu(ServerPlayer p, double st) {
		if (may.dangChoi() && doi.contains(p.getUUID()) && trongSan(p)) diem(p.getUUID()).chiu += Math.max(0, st);
	}

	void nguoiChet(ServerPlayer p) {
		if (may.dangChoi() && doi.contains(p.getUUID()) && trongSan(p)) MoRaid.phat(n -> n.nguoiChet(this, p));
	}

	private void xoaQuai() {
		List<Con> ds = List.copyOf(quai.values());
		quai.clear();
		for (Con c : ds) {
			if (c.m.isRemoved()) continue;
			w().sendParticles(ParticleTypes.POOF, c.m.getX(), c.m.getY(0.5), c.m.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
			c.m.discard();
		}
	}

	private boolean trongSan(Entity e) {
		return e.level() == w() && Math.hypot(e.getX() - san.tam().x, e.getZ() - san.tam().z) <= TAM_SAN;
	}

	// ---------- Chữ và tiếng ----------
	private List<ServerPlayer> khanGia() {
		List<ServerPlayer> ra = new ArrayList<>();
		for (UUID u : doi) if (s.getPlayerList().getPlayer(u) instanceof ServerPlayer p && trongSan(p)) ra.add(p);
		return ra;
	}

	private void noi(String chu, ChatFormatting mau) {
		for (ServerPlayer p : khanGia()) Chu.chat(p, chu, mau);
	}

	/** Lý do do gói khác đưa có thể thiếu dấu chấm. */
	static String cau(@Nullable String s) {
		String x = s == null ? "" : s.strip();
		return x.isEmpty() || ".!?".indexOf(x.charAt(x.length() - 1)) >= 0 ? x : x + ".";
	}

	private void tieuDe(String chu, int rgb) {
		for (ServerPlayer p : khanGia()) if (p.connection != null) p.connection.send(new ClientboundSetTitleTextPacket(Chu.hien(chu, rgb)));
	}

	private void tieng(SoundEvent t, float to, float cao) {
		w().playSound(null, san.tam().x, san.tam().y, san.tam().z, t, SoundSource.HOSTILE, 4 * to, cao); // cỡ 4 thì cả sân cùng nghe
	}
}
