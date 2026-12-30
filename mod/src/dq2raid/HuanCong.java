package dq2raid;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.KhoiTam;
import dq2nen.Nhip2;
import dq2nen.Qua2;
import dq2nen.So2;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dq2raid.MoRaid.KetQua;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.LenhChoi;
import dqchung.Man;
import dqchung.Ngay;
import dqchung.Nut;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Huân công và quân nhu. Hết trận cộng "raid2.cong" theo số đợt đã qua và tầng, thắng thì mở "raid2.tang". Trang Quân Nhu đổi công lấy
 * đồ viết ở dq2/raid/qn_*.json. Đồ trận không nằm trong túi: hồ sơ giữ số lượng, mang theo một món, mỗi trận dùng một lần.
 */
public final class HuanCong implements Goi2, MoRaid.Nghe {
	static final String TRANG = "quannhu", NHO = "raid-huan-cong", SO_NO = "raid_huancong";
	static final String CONG = "raid2.cong", TANG = "raid2.tang", MANG = "raid2.mang";
	static final int MOI_DOT = 10, THEM_TANG = 2, TANG_THEM_TOI_DA = 20, RAID_CU = 5;
	private static final int BUOC = 10;

	record Mon(String ma, String ten, String moTa, String nhom, String tran, String bieuTuong, Map<String, Integer> nhan, JsonObject so) {
		int gia() {
			return Json2.nguyen(so, "gia", 0);
		}

		int tranNgay() {
			return Json2.nguyen(so, "tran_ngay", 0);
		}

		double so(String k) {
			return Json2.so(so, k, 0);
		}
	}

	/** Phần của một trận, cất trong Tran.nho() nên mất cùng trận. */
	static final class SoTran {
		/** Đợt đầu tiên mỗi người có mặt: vào muộn chỉ tính công từ đợt ấy. */
		final Map<UUID, Integer> tuDot = new HashMap<>();
		final Set<UUID> daDung = new HashSet<>();
		/** Người gục đã thấy một nhịp, nhịp sau bùa mới kéo. */
		final Set<UUID> choKeo = new HashSet<>();
		final Set<Mob> quai = new LinkedHashSet<>();
		final List<Thap> thap = new ArrayList<>();
		int qua;
		boolean het;
		@Nullable UUID chuong;
		int chuongCon;
	}

	static final class Thap {
		final UUID khoi = UUID.randomUUID();
		final UUID chu;
		final BlockPos o;
		final double tam, st;
		final int nhip;
		int cho;

		Thap(UUID chu, BlockPos o, double tam, double st, int nhip) {
			this.chu = chu;
			this.o = o;
			this.tam = tam;
			this.st = st;
			this.nhip = nhip;
		}
	}

	// ---------- Luật thuần ----------
	static int moiDot(int tang) {
		return MOI_DOT + THEM_TANG * Math.clamp(tang - 1, 0, TANG_THEM_TOI_DA);
	}

	/** Công của số đợt đã qua ở tầng ấy; thua còn một nửa. */
	static long tinh(int dotQua, int tang, boolean thua) {
		long c = (long) Math.max(0, dotQua) * moiDot(tang);
		return thua ? c / 2 : c;
	}

	/** Số đợt được tính cho một người: thắng là qua hết, còn lại là số đợt đã xong, trừ những đợt trước lúc người ấy vào. */
	static int dotDuoc(KetQua kq, int soDot, int qua, int tuDot) {
		return Math.max(0, (kq == KetQua.THANG ? soDot : qua) - Math.max(1, tuDot) + 1);
	}

	static long daMuaHomNay(long ngayMua, long daMua, long nay) {
		return ngayMua == nay ? daMua : 0;
	}

	static @Nullable String lyDoKhongDoi(long cong, int gia, long daMua, int tranNgay) {
		if (daMua >= tranNgay) return "Hôm nay món này đổi đủ rồi, sang ngày game mới lại có.";
		return cong < gia ? "Còn thiếu " + (gia - cong) + " huân công." : null;
	}

	/** Đổi đồ trận xong có tự mang món mới không: chỉ khi chưa vào trận và tay đang trống (chưa chọn, hay món đã chọn hết sạch). */
	static boolean nenMang(boolean trongTran, long conDangMang) {
		return !trongTran && conDangMang <= 0;
	}

	static @Nullable String lyDoKhongDung(boolean het, boolean coMon, boolean daDung, long con, boolean trongSan) {
		if (het) return "Trận đã ngã ngũ, để dành món ấy cho trận sau.";
		if (!coMon) return "Bạn chưa mang món đồ trận nào. Chọn ở trang Quân Nhu trước khi vào sân.";
		if (daDung) return "Trận này bạn đã dùng lượt của mình rồi.";
		if (con <= 0) return "Món đang mang đã hết, đổi thêm ở trang Quân Nhu.";
		return trongSan ? null : "Phải đứng trong sân mới dùng được.";
	}

	/** Bùa đợi đúng một nhịp: gói khác (giao kèo không ai gục) còn phải thấy người ấy đã gục, bất kể gói nào được gọi trước. */
	static boolean chinKeo(Set<UUID> choKeo, UUID ai, boolean guc) {
		if (guc) return !choKeo.add(ai);
		choKeo.remove(ai);
		return false;
	}

	static int chonGan(List<Vec3> ds, Vec3 tu, double tam) {
		int chon = -1;
		double gan = tam * tam;
		for (int i = 0; i < ds.size(); i++) {
			double d = ds.get(i).distanceToSqr(tu);
			if (d <= gan) {
				gan = d;
				chon = i;
			}
		}
		return chon;
	}

	static double satThuongThap(double st, double stTang, int tang) {
		return st + stTang * Math.clamp(tang - 1, 0, TANG_THEM_TOI_DA);
	}

	static String loiKet(KetQua kq, int dotQua, int tang, long cong) {
		if (cong <= 0) return "Chưa qua đợt nào nên trận này chưa có huân công.";
		return (kq == KetQua.THUA ? "Thua vẫn giữ một nửa: +" : "+") + cong + " huân công (" + dotQua + " đợt, mỗi đợt " + moiDot(tang)
			+ " ở tầng " + tang + "). Gõ /quannhu để đổi đồ.";
	}

	/** Người vắng lúc chia: cộng dồn công, giữ tầng cao nhất; tang 0 là không mở tầng nào. */
	static void ghiNo(JsonObject so, UUID ai, long cong, int tang) {
		if (cong <= 0 && tang <= 0) return;
		JsonObject o = so.get(ai.toString()) instanceof JsonObject x ? x : new JsonObject();
		o.addProperty("cong", Json2.nguyen(o, "cong", 0) + cong);
		o.addProperty("tang", Math.max(Json2.nguyen(o, "tang", 0), tang));
		so.add(ai.toString(), o);
	}

	static List<Mon> danhSach(Map<String, JsonObject> raid) {
		List<Mon> ra = new ArrayList<>();
		for (var e : raid.entrySet()) if (Json2.chu(e.getValue(), "kieu", "").equals("quan_nhu")) ra.add(doc(e.getKey(), e.getValue()));
		ra.sort(Comparator.comparingInt((Mon m) -> List.of("tran", "nguyen_lieu", "trang_tri").indexOf(m.nhom())).thenComparingInt(Mon::gia));
		return ra;
	}

	private static Mon doc(String ma, JsonObject o) {
		Map<String, Integer> nhan = new LinkedHashMap<>();
		if (o.get("nhan") instanceof JsonObject n) n.entrySet().forEach(x -> nhan.put(x.getKey(), x.getValue().getAsInt()));
		return new Mon(ma, Json2.chu(o, "ten", ma), Json2.chu(o, "mo_ta", ""), Json2.chu(o, "nhom", ""), Json2.chu(o, "tran", ""),
			Json2.chu(o, "bieu_tuong", "minecraft:chest"), nhan, o.getAsJsonObject("so"));
	}

	private static @Nullable Mon mon(String ma) {
		JsonObject o = ma.isEmpty() ? null : Kho2.mot("raid", ma);
		return o != null && Json2.chu(o, "kieu", "").equals("quan_nhu") ? doc(ma, o) : null;
	}

	static SoTran so(MoRaid.Tran t) {
		return (SoTran) t.nho().computeIfAbsent(NHO, k -> new SoTran());
	}

	// ---------- Đăng ký ----------
	@Override
	public void dangKy() {
		MoRaid.NGHE.add(this);
		So2.trang(TRANG, "Raid", "Quân Nhu", "minecraft:chest", () -> Bat.co("raid2"), this::ve, this::bam);
		LenhChoi.dang("quannhu", (p, a) -> {
			if (a.length > 0 && a[0].equals("dung")) dung(p);
			else So2.moTrang(p, TRANG);
		}, () -> Bat.co("raid2"));
		Nhip2.RAID_THANG.add(HuanCong::raidCu);
		// quái đổi xác (xác sống ngâm nước) không báo quaiSinh lần nữa: thay trong sổ để tháp và chuông còn thấy con mới
		ServerLivingEntityEvents.MOB_CONVERSION.register((cu, moi, kieu) -> {
			if (!(cu.level() instanceof ServerLevel w)) return;
			for (ServerPlayer p : w.getServer().getPlayerList().getPlayers()) {
				MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
				if (t != null && so(t).quai.remove(cu)) so(t).quai.add(moi);
			}
		});
		Nhip2.VAO.add(p -> {
			UUID id = p.getUUID();
			MinecraftServer s = p.level().getServer();
			Nhip2.sau(40, () -> traNo(s, id)); // đợi hồ sơ của người vừa vào nạp xong
		});
	}

	// ---------- Cộng công ----------
	private static void nhanCong(ServerPlayer p, long cong, int tang) {
		if (cong > 0) HoSo.congSo(p, CONG, cong);
		if (tang > HoSo.docSo(p, TANG)) HoSo.ghiSo(p, TANG, tang);
	}

	private static void traCong(MoRaid.Tran t, SoTran s, KetQua kq) {
		MinecraftServer may = t.w() == null ? null : t.w().getServer();
		for (UUID u : MayTrang.duPhan(t)) {
			int dot = dotDuoc(kq, t.soDot(), s.qua, s.tuDot.getOrDefault(u, 1));
			long cong = tinh(dot, t.tang(), kq == KetQua.THUA);
			int tang = kq == KetQua.THANG ? t.tang() : 0;
			ServerPlayer p = may == null ? null : may.getPlayerList().getPlayer(u);
			if (p == null) {
				ghiNo(SoTG.so(SO_NO), u, cong, tang);
				SoTG.ghi(SO_NO);
				continue;
			}
			nhanCong(p, cong, tang);
			Chu.chat(p, loiKet(kq, dot, t.tang(), cong), ChatFormatting.GOLD);
		}
	}

	private static void raidCu(MinecraftServer s, Set<UUID> ai) {
		if (!Bat.co("raid2")) return;
		for (UUID u : ai) {
			if (MoRaid.cua.apply(u) != null) continue; // trận mới đã tính công riêng
			ServerPlayer p = s.getPlayerList().getPlayer(u);
			if (p == null) {
				ghiNo(SoTG.so(SO_NO), u, RAID_CU, 0);
				SoTG.ghi(SO_NO);
				continue;
			}
			nhanCong(p, RAID_CU, 0);
			Chu.chat(p, "Thắng raid được thêm " + RAID_CU + " huân công, gõ /quannhu để xem.", ChatFormatting.GOLD);
		}
	}

	private static void traNo(MinecraftServer s, UUID id) {
		ServerPlayer p = s.getPlayerList().getPlayer(id);
		JsonObject so = SoTG.so(SO_NO);
		if (p == null || !(so.get(id.toString()) instanceof JsonObject o)) return;
		long cong = Json2.nguyen(o, "cong", 0);
		nhanCong(p, cong, Json2.nguyen(o, "tang", 0));
		so.remove(id.toString());
		SoTG.ghi(SO_NO);
		if (cong > 0) Chu.chat(p, "Lúc chia công bạn đang vắng, giờ nhận bù " + cong + " huân công.", ChatFormatting.GOLD);
	}

	// ---------- Theo trận ----------
	@Override
	public void batDau(MoRaid.Tran t) {
		ghiTen(t, so(t), 1);
	}

	@Override
	public void moDot(MoRaid.Tran t, int dot) {
		ghiTen(t, so(t), dot);
	}

	@Override
	public void nhip(MoRaid.Tran t, int tuoi) {
		SoTran s = so(t);
		if (s.het) return;
		ghiTen(t, s, Math.max(t.dot(), s.qua + 1)); // vào giữa giờ nghỉ thì tính từ đợt sau
		tuKeoDay(t, s);
		keoQuai(t, s);
		for (Thap h : List.copyOf(s.thap)) ban(t, s, h); // hạ quái có thể làm trận ngã ngũ ngay, lúc đó danh sách tháp bị dọn
	}

	@Override
	public void nghi(MoRaid.Tran t, int dotVuaXong) {
		SoTran s = so(t);
		s.qua = Math.max(s.qua, dotVuaXong);
		goDo(s);
	}

	@Override
	public void quaiSinh(MoRaid.Tran t, Mob m) {
		so(t).quai.add(m);
	}

	@Override
	public void quaiHa(MoRaid.Tran t, LivingEntity m, @Nullable ServerPlayer p) {
		so(t).quai.remove(m);
	}

	@Override
	public void het(MoRaid.Tran t, KetQua kq) {
		SoTran s = so(t);
		if (s.het) return;
		s.het = true;
		goDo(s);
		traCong(t, s, kq);
	}

	@Override
	public void don(MoRaid.Tran t) {
		SoTran s = so(t);
		goDo(s);
		s.quai.clear();
	}

	/** Ghi đợt đầu của người mới thấy và nhắc món họ đang mang. */
	private static void ghiTen(MoRaid.Tran t, SoTran s, int dot) {
		for (UUID u : t.doi()) {
			if (s.tuDot.putIfAbsent(u, dot) != null || t.w() == null) continue;
			ServerPlayer p = t.w().getServer().getPlayerList().getPlayer(u);
			Mon x = p == null ? null : mon(HoSo.docChu(p, MANG));
			if (x == null || co(p, x.ma()) <= 0) continue;
			String dau = x.tran().equals("dung_day") ? ": gục là bùa tự kéo dậy, chỉ một lượt. Muốn để dành cứu bạn thì đứng sát người gục rồi bấm "
				: ", dùng được một lần. ";
			p.sendSystemMessage(Chu.hien("Bạn mang theo " + x.ten() + dau, ChatFormatting.GOLD)
				.append(Component.literal("[Dùng]").withStyle(y -> y.withColor(ChatFormatting.AQUA).withInsertion("qt:hien").withClickEvent(new ClickEvent.RunCommand("/quannhu dung"))))
				.append(Chu.hien(" hoặc gõ /quannhu dung.", ChatFormatting.GOLD)));
		}
	}

	private static void goDo(SoTran s) {
		for (Thap h : s.thap) KhoiTam.go(h.khoi);
		s.thap.clear();
		s.chuongCon = 0;
	}

	// ---------- Đồ trận ----------
	private static long co(ServerPlayer p, String ma) {
		return HoSo.docSo(p, "raid2.co." + ma);
	}

	private static void tinhLuot(MoRaid.Tran t, SoTran s, ServerPlayer p, Mon x) {
		s.daDung.add(p.getUUID());
		HoSo.ghiSo(p, "raid2.co." + x.ma(), Math.max(0, co(p, x.ma()) - 1));
		t.bao(p.getGameProfile().name() + " vừa dùng " + x.ten());
	}

	private void dung(ServerPlayer p) {
		if (!Bat.co("raid2")) return;
		MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
		if (t == null || Guc.dangGuc(p)) { // nút trên màn hình không qua cửa lệnh nên phải hỏi gục ở đây
			Chu.chat(p, t == null ? "Đồ trận chỉ dùng được khi đang đánh raid." : Guc.CHUA_DUNG, ChatFormatting.YELLOW);
			return;
		}
		SoTran s = so(t);
		Mon x = mon(HoSo.docChu(p, MANG));
		String ly = lyDoKhongDung(s.het, x != null, s.daDung.contains(p.getUUID()), x == null ? 0 : co(p, x.ma()), t.nguoi().contains(p));
		if (ly == null) ly = switch (x.tran()) {
			case "thuoc" -> thuoc(t, x);
			case "thap" -> dungThap(t, s, p, x);
			case "chuong" -> rung(t, s, p, x);
			case "dung_day" -> cuuBan(t, p, x);
			default -> "Món này không dùng trong trận được.";
		};
		if (ly == null) tinhLuot(t, s, p, x);
		else Chu.chat(p, ly, ChatFormatting.YELLOW);
	}

	private static void tieng(ServerLevel w, BlockPos o, SoundEvent am, float cao) {
		w.playSound(null, o, am, SoundSource.PLAYERS, 1, cao);
	}

	private static @Nullable String thuoc(MoRaid.Tran t, Mon x) {
		if (TangSau.camHoi(t)) return "Khế Khát Chiến đang chặn mọi thứ hồi máu. Để dành tới lúc nghỉ hãy uống.";
		List<ServerPlayer> ds = t.nguoi().stream().filter(q -> !Guc.dangGuc(q)).toList();
		if (ds.stream().allMatch(q -> q.getHealth() >= q.getMaxHealth())) return "Cả đội đang đầy máu, để dành đã.";
		for (ServerPlayer q : ds) {
			q.heal((float) x.so("mau"));
			q.addEffect(new MobEffectInstance(MobEffects.REGENERATION, (int) (x.so("giay") * 20), 0));
			t.w().sendParticles(ParticleTypes.HEART, q.getX(), q.getY() + 2, q.getZ(), 6, 0.4, 0.3, 0.4, 0);
			tieng(t.w(), q.blockPosition(), SoundEvents.BREWING_STAND_BREW, 1.2f);
		}
		return null;
	}

	private static void vucDay(ServerPlayer p, Mon x) {
		p.setHealth(Math.min(p.getMaxHealth(), Math.max(p.getHealth(), (float) x.so("mau"))));
		tieng(p.level(), p.blockPosition(), SoundEvents.PLAYER_LEVELUP, 0.8f);
		p.level().sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.5, p.getZ(), 10, 0.5, 0.4, 0.5, 0);
	}

	private static @Nullable String cuuBan(MoRaid.Tran t, ServerPlayer p, Mon x) {
		ServerPlayer ban = t.nguoi().stream().filter(q -> q != p && Guc.dangGuc(q) && q.distanceTo(p) <= x.so("gan"))
			.min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
		if (ban == null) return "Bùa tự chạy khi bạn gục. Muốn cứu người khác thì đứng sát người đang gục rồi bấm lại.";
		if (!Guc.ep(ban, false)) return "Chưa kéo được người ấy dậy, thử lại.";
		MayTrang.congDo(t, p.getUUID(), ban.getUUID());
		vucDay(ban, x);
		Chu.chat(ban, p.getGameProfile().name() + " dùng bùa kéo bạn đứng dậy.", ChatFormatting.GREEN);
		return null;
	}

	private static void tuKeoDay(MoRaid.Tran t, SoTran s) {
		for (ServerPlayer p : t.nguoi()) {
			if (!chinKeo(s.choKeo, p.getUUID(), Guc.dangGuc(p)) || s.daDung.contains(p.getUUID())) continue;
			Mon x = mon(HoSo.docChu(p, MANG));
			if (x == null || !x.tran().equals("dung_day") || co(p, x.ma()) <= 0 || !Guc.ep(p, false)) continue;
			if (t instanceof MayTrang.Khung k) k.tuDay(p.getUUID());
			vucDay(p, x);
			tinhLuot(t, s, p, x);
			Chu.chat(p, "Bùa đứng dậy đã kéo bạn lên. Lượt này hết rồi, giữ máu.", ChatFormatting.GREEN);
		}
	}

	private static List<Mob> quaiSong(SoTran s) {
		s.quai.removeIf(m -> m.isRemoved() || !m.isAlive());
		return List.copyOf(s.quai);
	}

	private static @Nullable String dungThap(MoRaid.Tran t, SoTran s, ServerPlayer p, Mon x) {
		if (t.conSong() <= 0) return "Trong sân chưa có quái nào, đợi chúng ra rồi hãy dựng.";
		BlockPos o = p.blockPosition().relative(p.getDirection());
		Thap h = new Thap(p.getUUID(), o, x.so("tam"), satThuongThap(x.so("st"), x.so("st_tang"), t.tang()), (int) x.so("nhip"));
		if (!KhoiTam.dat(t.w(), o, Blocks.SPRUCE_FENCE.defaultBlockState(), MayTrang.HAN_DOT, h.khoi)) return "Chỗ trước mặt không dựng được, quay sang ô trống.";
		KhoiTam.dat(t.w(), o.above(), Blocks.SOUL_LANTERN.defaultBlockState(), MayTrang.HAN_DOT, h.khoi);
		s.thap.add(h);
		tieng(t.w(), o, SoundEvents.ARMOR_STAND_PLACE, 0.8f);
		return null;
	}

	/** Đạn của tháp tính công cho người dựng; người ấy gục hay rời sân thì người khác trong đội đứng tên. */
	private static void ban(MoRaid.Tran t, SoTran s, Thap h) {
		h.cho += BUOC;
		if (h.cho < h.nhip) return;
		h.cho = 0;
		ServerPlayer chu = t.nguoi().stream().filter(q -> !Guc.dangGuc(q)).min(Comparator.comparingInt(q -> q.getUUID().equals(h.chu) ? 0 : 1)).orElse(null);
		List<Mob> ds = quaiSong(s);
		Vec3 dinh = Vec3.atCenterOf(h.o.above());
		int i = chonGan(ds.stream().map(Mob::position).toList(), dinh, h.tam);
		if (chu == null || i < 0) return;
		Mob m = ds.get(i);
		Vec3 duong = m.getEyePosition().subtract(dinh);
		for (double d = 0.8; d < duong.length(); d += 0.8) {
			Vec3 c = dinh.add(duong.normalize().scale(d));
			t.w().sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		}
		tieng(t.w(), h.o, SoundEvents.ARROW_SHOOT, 0.9f);
		CongSu.mayDanh(() -> GayDon.don(chu, m, h.st));
	}

	private static @Nullable String rung(MoRaid.Tran t, SoTran s, ServerPlayer p, Mon x) {
		List<Mob> ds = quaiSong(s);
		if (ds.isEmpty()) return "Trong sân chưa có quái nào để gọi, đợi chúng ra đã.";
		s.chuong = p.getUUID();
		s.chuongCon = (int) (x.so("giay") * 20);
		for (Mob m : ds) {
			m.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, s.chuongCon, 1));
			m.addEffect(new MobEffectInstance(MobEffects.GLOWING, s.chuongCon, 0));
		}
		tieng(t.w(), p.blockPosition(), SoundEvents.BELL_BLOCK, 1);
		keoQuai(t, s);
		return null;
	}

	/** Chuông còn ngân thì quái cứ nhắm người rung. */
	private static void keoQuai(MoRaid.Tran t, SoTran s) {
		if (s.chuongCon <= 0) return;
		s.chuongCon -= BUOC;
		for (ServerPlayer p : t.nguoi()) {
			if (!p.getUUID().equals(s.chuong) || Guc.dangGuc(p) || p.isCreative()) continue;
			for (Mob m : quaiSong(s)) {
				m.setTarget(p);
				m.getNavigation().moveTo(p, 1.1);
			}
		}
	}

	// ---------- Trang Quân Nhu ----------
	private void ve(ServerPlayer p, Man m) {
		long cong = HoSo.docSo(p, CONG), nay = Ngay.homNay(p.level().getServer());
		boolean trongTran = MoRaid.cua.apply(p.getUUID()) != null;
		String mang = HoSo.docChu(p, MANG);
		Mon dang = mon(mang);
		m.them(Khoi.the("Huân công: " + cong).mon("minecraft:chest"));
		m.them(Khoi.dong("Đánh raid để có công: mỗi đợt đã qua được " + MOI_DOT + ", tầng cao được thêm, thua giữ một nửa. Lượt đổi tính lại mỗi ngày game."));
		Khoi k = Khoi.dong(dang == null ? "Chưa mang món đồ trận nào." : "Đang mang: " + dang.ten() + " (còn " + co(p, mang) + ")");
		if (trongTran && dang != null) k.nut("dung", "Dùng ngay");
		m.them(k);
		String nhom = "";
		for (Mon x : danhSach(Kho2.tatCa("raid"))) {
			if (!x.nhom().equals(nhom)) {
				nhom = x.nhom();
				m.them(Khoi.dong(nhom.equals("tran") ? "Đồ dùng trong trận, mang một món, dùng một lần" : nhom.equals("nguyen_lieu") ? "Nguyên liệu" : "Trang trí").mau("gold"));
			}
			long mua = daMuaHomNay(HoSo.docSo(p, "raid2.ngay." + x.ma()), HoSo.docSo(p, "raid2.mua." + x.ma()), nay);
			Khoi o = Khoi.the(x.ten() + ": " + x.gia() + " công, hôm nay đã đổi " + mua + "/" + x.tranNgay() + (x.tran().isEmpty() ? "" : ", đang có " + co(p, x.ma())))
				.mon(x.bieuTuong()).nut("doi:" + x.ma(), "Đổi");
			if (!x.tran().isEmpty()) o.nut(new Nut("mang:" + x.ma(), x.ma().equals(mang) ? "Đang mang" : "Mang theo", trongTran || x.ma().equals(mang)));
			m.them(o).them(Khoi.dong(x.moTa()));
		}
	}

	private void bam(ServerPlayer p, String nut) {
		if (nut.startsWith("doi:")) doi(p, nut.substring(4));
		else if (nut.startsWith("mang:")) mang(p, nut.substring(5));
		else if (nut.equals("dung")) dung(p);
		So2.moTrang(p, TRANG);
	}

	private static void doi(ServerPlayer p, String ma) {
		Mon x = mon(ma);
		if (x == null) return;
		long nay = Ngay.homNay(p.level().getServer()), cong = HoSo.docSo(p, CONG);
		long mua = daMuaHomNay(HoSo.docSo(p, "raid2.ngay." + ma), HoSo.docSo(p, "raid2.mua." + ma), nay);
		String ly = lyDoKhongDoi(cong, x.gia(), mua, x.tranNgay());
		if (ly != null) {
			Chu.chat(p, ly, ChatFormatting.YELLOW);
			return;
		}
		HoSo.ghiSo(p, CONG, cong - x.gia());
		HoSo.ghiSo(p, "raid2.ngay." + ma, nay);
		HoSo.ghiSo(p, "raid2.mua." + ma, mua + 1);
		if (x.tran().isEmpty()) {
			x.nhan().forEach((qua, so) -> Qua2.trao(p, qua, so, "quân nhu"));
			return;
		}
		HoSo.congSo(p, "raid2.co." + ma, 1);
		Mon dang = mon(HoSo.docChu(p, MANG));
		if (nenMang(MoRaid.cua.apply(p.getUUID()) != null, dang == null ? 0 : co(p, dang.ma()))) HoSo.ghiChu(p, MANG, ma);
		Chu.chat(p, "Đã đổi " + x.ten() + ", bạn đang có " + co(p, ma) + "."
			+ (ma.equals(HoSo.docChu(p, MANG)) ? " Đây là món bạn mang theo." : " Muốn dùng nó thì chọn Mang theo trước khi vào trận."), ChatFormatting.GREEN);
	}

	private static void mang(ServerPlayer p, String ma) {
		Mon x = mon(ma);
		if (x == null || x.tran().isEmpty()) return;
		if (MoRaid.cua.apply(p.getUUID()) != null) {
			Chu.chat(p, "Vào trận rồi thì không đổi món mang theo được.", ChatFormatting.YELLOW);
			return;
		}
		HoSo.ghiChu(p, MANG, ma);
		Chu.chat(p, "Trận tới bạn mang theo " + x.ten() + ".", ChatFormatting.GREEN);
	}
}
