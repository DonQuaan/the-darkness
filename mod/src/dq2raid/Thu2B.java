package dq2raid;

import com.google.gson.JsonObject;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.GayDon;
import dq2nen.Goi2;
import dq2nen.KhoiTam;
import dq2nen.Khoi2;
import dq2nen.Kho2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Qua2;
import dq2nen.SoTG;
import dq2raid.MoRaid.KetQua;
import dq2raid.RuongRaid.Ruong;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.LenhChoi;
import dqchung.ManHinh;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.jspecify.annotations.Nullable;

/**
 * Bài tự kiểm trong game /dq20 thu raid-2: dòng 13 tới 24 của bảng 4A. Trận thật trên sân thật với hai người giả; chỉ có đề bài (số đợt, không chiến dịch)
 * và quái thả ra là do bài chọn, và đồng hồ của trận được tua qua các quãng chờ. Mỗi phần tự dọn rồi mới sang phần sau, nên một phần hỏng không kéo phần khác.
 */
final class Thu2B implements Goi2 {
	private static final String A = "ThuRaid2A", B = "ThuRaid2B";
	/** Sân có cả nền khô (quanh tâm) lẫn nước cạn; dùng một sân cho mọi phần để chỉ dán một lần. */
	private static final String SAN = "dam_nong";
	/** Một loài thân xác sống chỉ hồi máu khi ướt (bài luôn đặt nó trên nền khô), và một loài thân nhầy không có nết phân thân. */
	private static final String XAC = "q_san_chuong_x_dam_mua", NHAY = "q_bien_sau_bun_nuot";
	/** Quá chừng này tick thì các phần còn lại không chạy nữa: cả bài phải dưới 10 phút. */
	private static final int HAN_BAI = 10_500;
	/** Khoá cha đứng trước khoá con: cha tắt thì con luôn đọc ra tắt. uyhiep để tắt cho số đo đòn đánh không bị chia. */
	private static final List<String> KHOA = List.of("mien", "so2", "nd", "nd.quai", "nd.boss", "raid2", "raid2.sau", "raid2.ruong", "uyhiep");
	private static final String BUA = "qn_bua_dung_day", THAP = "qn_thap_no", KIM = "minecraft:diamond", TRO = "nl:tro_canh";

	@Override
	public void dangKy() {
		BaiThu2.dang("raid-2", b -> new Luot(b).soan());
	}

	/** Dòng log tính là lỗi của mod: mọi bộ ghi tên dq*, trừ đúng ngoại lệ cố ý của bài tự kiểm bộ móc (lời "co y"). */
	static boolean laLoi(@Nullable String boGhi, Level muc, String chu, @Nullable Throwable nem) {
		return muc.isMoreSpecificThan(Level.ERROR) && boGhi != null && boGhi.startsWith("dq") && !chu.startsWith("[Thu]")
			&& (nem == null || !"co y".equals(nem.getMessage()));
	}

	/** Nghe log trong lúc chạy: đếm lỗi của mod và bắt câu từ chối mở trận. */
	private static final class NgheLog extends AbstractAppender {
		final Queue<String> loi = new ConcurrentLinkedQueue<>();
		volatile String tuChoi = "";

		NgheLog() {
			super("dq2-thu-raid-2", null, null, true, Property.EMPTY_ARRAY);
		}

		@Override
		public void append(LogEvent e) {
			String chu = e.getMessage().getFormattedMessage();
			if (chu.startsWith("[Raid2] khong mo duoc")) tuChoi = chu;
			if (laLoi(e.getLoggerName(), e.getLevel(), chu, e.getThrown())) loi.add(chu);
		}

		private static org.apache.logging.log4j.core.Logger goc() {
			return (org.apache.logging.log4j.core.Logger) LogManager.getRootLogger();
		}

		void gan() {
			start();
			goc().addAppender(this);
		}

		void go() {
			goc().removeAppender(this);
			stop();
		}
	}

	/** Một lượt chạy bài. Mọi trạng thái nằm ở đây nên mất cùng lượt chạy. */
	private static final class Luot implements MoRaid.Nghe {
		private final BaiThu2.Bai b;
		private final CauThu cau = new CauThu("raid-2", CauThu.RAID2);
		/** Phần đang chạy, để báo đúng những câu bị bỏ khi một bước của nó hỏng. */
		private String phanNay = "";
		private final MinecraftServer s;
		private final NgheLog log = new NgheLog();
		private final List<MoRaid.Nghe> ngheGoc = List.copyOf(MoRaid.NGHE);
		private final Set<String> daKiem = new HashSet<>();
		/** Người vừa hồi sinh có thể không còn là người giả của Carpet: phần sau phải gọi người mới. */
		private final Set<String> canThay = new HashSet<>();
		private final Map<UUID, Map<String, Long>> hoSoSo = new HashMap<>();
		private final Map<UUID, String> hoSoMang = new HashMap<>();
		private final Map<UUID, Double> heSo = new HashMap<>();
		private int batDauBai;
		/** Bước trước của phần này đã hỏng: bỏ các bước còn lại của phần. */
		private boolean bo;
		private @Nullable TranRaid t;
		private boolean dangMo;
		private @Nullable KetQua kq;
		/** Giữ đợt đang đánh chưa xong dù sân đã sạch quái. */
		private boolean giu;
		private int soDot = 3;
		private @Nullable Runnable khiBatDau, khiDon;

		Luot(BaiThu2.Bai b) {
			this.b = b;
			s = b.s;
		}

		// ---------- Trận gọi ----------
		@Override public void batDau(MoRaid.Tran x) {
			if (!(x instanceof TranRaid r)) return;
			t = r;
			dangMo = true;
			if (khiBatDau != null) khiBatDau.run();
		}

		@Override public boolean choXong(MoRaid.Tran x, int dot) {
			return !giu;
		}

		@Override public void het(MoRaid.Tran x, KetQua k) {
			kq = k;
			for (UUID u : x.doi()) if (s.getPlayerList().getPlayer(u) instanceof ServerPlayer p) heSo.put(u, NguyenLieu.heSo(p));
		}

		@Override public void don(MoRaid.Tran x) {
			dangMo = false;
			if (khiDon != null) khiDon.run();
		}

		// ---------- Bước ----------
		private void lam(BaiThu2.Viec v) {
			b.lam(() -> {
				if (bo) return;
				try {
					v.chay();
				} catch (Exception | LinkageError e) {
					gay("bước này", e);
				}
			});
		}

		/** Đợi tới khi đúng; quá hạn thì tính là hỏng và bỏ phần còn lại của phần này, không bỏ cả bài. */
		private void doi(String y, int han, BooleanSupplier dung) {
			int[] n = {0};
			b.doi(y, han + 20, () -> {
				if (bo) return true;
				try {
					if (dung.getAsBoolean()) return true;
				} catch (RuntimeException | LinkageError e) {
					gay(y, e);
					return true;
				}
				if (++n[0] % 200 == 0) Khoi2.LOG.info("[Thu] raid-2 đang đợi: {}, {} tick", y, n[0]); // log im 30 giây thì bộ chạy máy thử tưởng bài đã dừng
				if (n[0] < han) return false;
				b.kiem("đợi quá " + han + " tick: " + y, false, tinhHinh());
				bo = true;
				cau.bo(phanNay, "đợi quá " + han + " tick: " + y);
				return true;
			});
		}

		private void nghi(int tick) {
			int[] n = {0};
			doi("nghỉ " + tick, tick + 5, () -> ++n[0] >= tick);
		}

		private void gay(String y, Throwable e) {
			Khoi2.LOG.warn("[Thu] raid-2: vướng ở {}", y, e);
			b.kiem(y + " chạy được", false, e + ", " + tinhHinh());
			bo = true;
			cau.bo(phanNay, "vướng ở " + y);
		}

		private void kiem(String dong, String y, boolean dung, Object thay) {
			daKiem.add(dong);
			b.kiem("4A-" + dong + " " + y, dung, thay);
			cau.cham("4A-" + dong + " " + y);
		}

		private static void boQua(String dong, String lyDo) {
			Khoi2.LOG.info("[Thu] BO QUA 4A-{}: {}", dong, lyDo);
		}

		private static void ghiChu(String dong, String chu) {
			Khoi2.LOG.info("[Thu] ghi chú 4A-{}: {}", dong, chu);
		}

		private String tinhHinh() {
			TranRaid x = t;
			return x == null || !dangMo ? "không có trận" : "bước " + x.may.gd().name().toLowerCase(java.util.Locale.ROOT) + ", đợt " + x.may.dot() + ", " + x.conSong() + " quái, " + x.nguoi().size() + " người đứng";
		}

		/** Một phần: gọi người, chạy, luôn dọn; dòng nào chưa có phép kiểm nào thì báo hỏng chứ không im. */
		private void phan(String ten, List<String> dong, Runnable than) {
			b.lam(() -> {
				daKiem.clear();
				phanNay = ten;
				bo = Nhip2.tick() - batDauBai > HAN_BAI;
				Khoi2.LOG.info("[Thu] raid-2: phần {}, tick {}{}", ten, Nhip2.tick() - batDauBai, bo ? ", quá giờ của bài nên không chạy" : "");
				if (bo) cau.bo(ten, "quá giờ của bài");
			});
			coMat();
			than.run();
			b.lam(() -> thu(this::donTran));
			int[] n = {0};
			b.doi("người rời sân", 160, () -> ++n[0] >= 140 || n[0] >= 15 && !oSan(A) && !oSan(B));
			b.lam(() -> {
				thu(this::donNguoi);
				for (String d : dong) if (!daKiem.contains(d)) b.kiem("4A-" + d + " chạy tới nơi", false, "một bước trước đó hỏng hoặc bài quá giờ, chưa thử được");
			});
		}

		private static void thu(Runnable r) {
			try {
				r.run();
			} catch (RuntimeException | LinkageError e) {
				Khoi2.LOG.error("[Thu] HONG raid-2: dọn vướng một chỗ", e);
			}
		}

		// ---------- Người giả ----------
		private @Nullable ServerPlayer tim(String ten) {
			return b.nguoi(ten);
		}

		private ServerPlayer p(String ten) {
			ServerPlayer x = b.nguoi(ten);
			if (x == null) throw new IllegalStateException("người giả " + ten + " không còn trên máy chủ");
			return x;
		}

		private boolean oSan(String ten) {
			return tim(ten) instanceof ServerPlayer x && x.level().dimension().identifier().toString().equals(MoiVao.CHIEU_SAN);
		}

		/** Hai người giả còn tươi, chơi sinh tồn, đứng trên đất. */
		private void coMat() {
			lam(() -> {
				for (String ten : List.copyOf(canThay)) thoat(ten);
			});
			doi("người giả cũ thoát", 60, () -> canThay.stream().allMatch(x -> tim(x) == null));
			lam(() -> {
				canThay.clear();
				for (String ten : List.of(A, B)) if (tim(ten) == null) b.lenh("player " + ten + " spawn");
			});
			doi("hai người giả vào", 200, () -> tim(A) != null && tim(B) != null);
			nghi(10);
			lam(() -> {
				for (String ten : List.of(A, B)) {
					ServerPlayer x = p(ten);
					luuHoSo(x);
					x.setGameMode(GameType.SURVIVAL); // gọi từ console thì Carpet cho chơi sáng tạo, raid không tính người ấy
					x.getInventory().clearContent();
					x.removeAllEffects();
					x.setHealth(x.getMaxHealth());
					x.getFoodData().setFoodLevel(20);
					xoaRuong(x.getUUID());
				}
			});
			doi("hai người đứng trên đất", 200, () -> List.of(p(A), p(B)).stream().allMatch(x -> x.onGround() || x.isInWater()));
		}

		private void thoat(String ten) {
			ServerPlayer cu = tim(ten);
			if (cu == null) return;
			b.lenh("player " + ten + " kill");
			Nhip2.sau(10, () -> { // sau hồi sinh thì lệnh của Carpet có thể không nhận người này nữa
				if (s.getPlayerList().getPlayer(cu.getUUID()) == cu) s.getPlayerList().remove(cu);
			});
		}

		/** Chết và hồi sinh qua đúng PlayerList.respawn. Không gọi die(): người giả của Carpet chết thật là thoát game. */
		private ServerPlayer chet(String ten) {
			ServerPlayer cu = p(ten);
			canThay.add(ten);
			if (t != null) t.nguoiChet(cu);
			ServerPlayer moi = s.getPlayerList().respawn(cu, false, Entity.RemovalReason.KILLED);
			moi.connection.player = moi;
			return moi;
		}

		private void dich(ServerPlayer x, Vec3 cho, float huong) {
			x.teleportTo(tran().w(), cho.x, cho.y, cho.z, Set.of(), huong, 0, true);
			x.setDeltaMovement(Vec3.ZERO);
			x.resetFallDistance();
		}

		private void luuHoSo(ServerPlayer x) {
			if (hoSoSo.containsKey(x.getUUID())) return;
			List<String> khoa = new ArrayList<>(List.of("raid2.cong", "raid2.tang", "raid2.xem", "raid2.co." + BUA, "raid2.co." + THAP, "quai." + XAC, "quai." + NHAY));
			JsonObject bang = Kho2.mot("bang", "nguyenlieu");
			if (bang != null && bang.get("muc") instanceof JsonObject m) m.keySet().forEach(k -> khoa.add("nl." + k));
			Map<String, Long> cu = new LinkedHashMap<>();
			for (String k : khoa) cu.put(k, HoSo.docSo(x, k));
			hoSoSo.put(x.getUUID(), cu);
			hoSoMang.put(x.getUUID(), HoSo.docChu(x, HuanCong.MANG));
		}

		private void traHoSo(ServerPlayer x) {
			Map<String, Long> cu = hoSoSo.get(x.getUUID());
			if (cu == null) return;
			cu.forEach((k, v) -> {
				if (HoSo.docSo(x, k) != v) HoSo.ghiSo(x, k, v);
			});
			String mang = hoSoMang.getOrDefault(x.getUUID(), "");
			if (!HoSo.docChu(x, HuanCong.MANG).equals(mang)) HoSo.ghiChu(x, HuanCong.MANG, mang);
		}

		private static void xoaRuong(UUID u) {
			if (SoTG.so(RuongRaid.SO).remove(u.toString()) != null) SoTG.ghi(RuongRaid.SO);
		}

		/** Quà còn nợ (phần túi đầy hỏng giữa chừng) mà để lại thì mấy giây sau vào túi, làm sai số đếm của phần khác. */
		private static void xoaNo(UUID u) {
			if (Qua2.soNo(u) > 0 && SoTG.so("qua").remove(u.toString()) != null) SoTG.ghi("qua");
		}

		// ---------- Trận ----------
		private TranRaid tran() {
			if (t == null) throw new IllegalStateException("chưa có trận");
			return t;
		}

		/** bLam: "di" nhận lời, "sau" ở lại, "guc" nhận lời rồi gục ngay nên không vào được. */
		private void moTran(int tang, int dot, boolean ngaRe, boolean phuoc, String bLam) {
			lam(() -> {
				soDot = dot;
				giu = false;
				kq = null;
				t = null;
				heSo.clear();
				MoRaid.NGHE.clear();
				for (MoRaid.Nghe n : ngheGoc) if ((ngaRe || !(n instanceof NgaRe)) && (phuoc || !(n instanceof Phuoc))) MoRaid.NGHE.add(n);
				MoRaid.NGHE.add(this);
				log.tuChoi = "";
				if (!MoRaid.mo.mo(p(A), tang)) throw new IllegalStateException("không mở được trận tầng " + tang);
				LenhChoi.chay(p(B), bLam.equals("sau") ? "goiraid sau" : "goiraid di");
				if (bLam.equals("guc") && !Guc.ep(p(B), true)) {
					boQua("20", "không làm người giả gục được (thiếu Hardcore Revival), thay bằng cho người ấy thoát ngay sau khi nhận lời");
					thoat(B);
				}
			});
			doi("sân dán xong và người vào sân", 1500, () -> t != null && dangMo && t.may.dangChoi() && p(A).level() == t.w() && (!bLam.equals("di") || p(B).level() == t.w()));
		}

		/** Tua hết giờ đếm hay giờ nghỉ để đợt kế mở ngay. */
		private void moDot(boolean giuDot) {
			lam(() -> {
				giu = giuDot;
				int cu = tran().may.dot();
				tran().may.nhip(MayTrang.NGHI_TOI_DA);
				if (tran().may.dot() != cu + 1) throw new IllegalStateException("tua mà đợt không mở: " + tinhHinh());
			});
		}

		/** Thôi giữ đợt và đợi tới giờ nghỉ sau đợt ấy. */
		private void toiNghi(int dotXong) {
			lam(() -> giu = false);
			doi("nghỉ sau đợt " + dotXong, 200, () -> {
				dietHet();
				return tran().may.gd() == MayTrang.Gd.NGHI && RuongRaid.ghi(tran()).xong == dotXong;
			});
		}

		private void toiHet(KetQua can) {
			lam(() -> giu = false);
			doi("trận ngã ngũ " + can, 200, () -> {
				if (kq == null) dietHet();
				return kq != null;
			});
		}

		/** Tua 15 giây xem kết quả rồi đợi mọi người về. */
		private void veNha() {
			lam(() -> tran().may.nhip(MayTrang.HET));
			doi("cả đội về ngoài sân", 200, () -> !dangMo && !oSan(A) && !oSan(B));
			nghi(10);
		}

		private void dietHet() {
			if (t != null && dangMo) for (Mob m : CongSu.quai(t)) m.kill(t.w());
		}

		private Mob tha(String ma, Vec3 cho, double mau, boolean dungYen) {
			Mob m = tran().tha(ma, 0);
			if (m == null) throw new IllegalStateException("không thả được " + ma);
			m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(mau);
			m.setHealth(m.getMaxHealth());
			m.setNoAi(dungYen);
			m.teleportTo(cho.x, cho.y, cho.z);
			m.setDeltaMovement(Vec3.ZERO);
			return m;
		}

		/** Chỗ đứng khô trên nền quanh tâm sân, lệch (x, z) so với tâm. */
		private Vec3 cho(double x, double z) {
			Vec3 tam = tran().san().tam();
			BlockPos o = CongSu.san(tran().w(), BlockPos.containing(tam.x + x, tam.y, tam.z + z));
			return o == null ? tam.add(x, 0, z) : Vec3.atBottomCenterOf(o);
		}

		private static String so(double v) {
			return String.format(java.util.Locale.ROOT, "%.2f", v);
		}

		// ---------- Dọn ----------
		private void donTran() {
			giu = false;
			khiBatDau = null;
			b.lenh("dq20 raid dung"); // trận còn đang mời thì bỏ ngay, đang đánh thì ngã ngũ
			if (t != null && dangMo) t.xong();
			dangMo = false;
			khiDon = null;
			if (s.overworld().getDifficulty() == Difficulty.PEACEFUL) s.setDifficulty(Difficulty.NORMAL, true);
		}

		private void donNguoi() {
			for (String ten : List.of(A, B)) {
				ServerPlayer x = tim(ten);
				if (x == null) continue;
				b.lenh("player " + ten + " stop");
				if (Guc.dangGuc(x)) Guc.ep(x, false);
				x.removeAllEffects();
				x.getInventory().clearContent();
				xoaRuong(x.getUUID());
				xoaNo(x.getUUID());
				traHoSo(x);
			}
		}

		// ---------- Soạn bài ----------
		void soan() {
			batDauBai = Nhip2.tick();
			MoRaid.SoanDot soanCu = MoRaid.soan;
			Difficulty khoCu = s.overworld().getDifficulty();
			JsonObject tuongCu = SoTG.so(TuongDich.SO).deepCopy(), kyLucCu = SoTG.so("raid2_sau").deepCopy();
			List<Boolean> cu = new ArrayList<>();
			b.don(cau::ket);
			b.don(() -> thu(this::donTran));
			b.don(() -> {
				MoRaid.NGHE.clear();
				MoRaid.NGHE.addAll(ngheGoc);
				MoRaid.soan = soanCu;
			});
			b.don(() -> {
				thu(this::donNguoi);
				for (String ten : List.of(A, B)) if (tim(ten) instanceof ServerPlayer x) {
					traHoSo(x);
					thoat(ten);
				}
				for (UUID u : hoSoSo.keySet()) {
					xoaRuong(u);
					xoaNo(u);
					if (SoTG.so(HuanCong.SO_NO).remove(u.toString()) != null) SoTG.ghi(HuanCong.SO_NO);
				}
			});
			b.don(() -> {
				traSo(TuongDich.SO, tuongCu);
				traSo("raid2_sau", kyLucCu);
				s.setDifficulty(khoCu, true);
			});
			b.don(() -> {
				for (int i = cu.size() - 1; i >= 0; i--) CongTac.dat(KHOA.get(i), cu.get(i));
			});
			b.don(log::go);
			b.lam(() -> {
				log.gan();
				for (String k : KHOA) {
					cu.add(Bat.co(k));
					CongTac.dat(k, !k.equals("uyhiep"));
				}
				if (khoCu == Difficulty.PEACEFUL) s.setDifficulty(Difficulty.NORMAL, true);
				MoRaid.soan = new MoRaid.SoanDot() {
					@Override public MoRaid.DeBai deBai(int soNguoi, int tang) {
						return new MoRaid.DeBai("", "tro", soDot, SAN);
					}

					@Override public MoRaid.Dot dot(MoRaid.Tran x, int dot) {
						return new MoRaid.Dot(List.of(), "");
					}
				};
			});
			phan("chết bốn lần, Yên bình", List.of("13", "17"), this::chetVaYenBinh);
			phan("công sự và tháp nỏ", List.of("14", "15", "16", "20"), this::congSu);
			phan("phước, bùa khi có hai người, rút lui", List.of("18", "21", "24"), this::phuocVaRut);
			phan("thua cả đội, thoát lúc đang xem", List.of("13", "18"), this::thuaCaDoi);
			phan("người không vào sân, thắng, mở rương", List.of("18", "20"), this::thangVaRuong);
			phan("tướng và cờ", List.of("22", "23"), this::tuongVaCo);
			phan("bùa khi một mình, giao kèo", List.of("21"), this::buaVaGiaoKeo);
			phan("tắt công tắc khi rương còn quà", List.of("19"), this::tatKhiConQua);
		}

		private static void traSo(String ma, JsonObject cu) {
			JsonObject so = SoTG.so(ma);
			for (String k : List.copyOf(so.keySet())) so.remove(k);
			cu.entrySet().forEach(e -> so.add(e.getKey(), e.getValue()));
			SoTG.ghi(ma);
		}

		// ---------- 13, 17 ----------
		private void chetVaYenBinh() {
			moTran(1, 3, false, false, "di");
			lam(() -> ghiChu("13", "người giả của Carpet chết thật là thoát game, nên bài gọi thẳng đường hồi sinh của game; màn hình chết phải xem bằng máy thật"));
			moDot(true);
			for (int i = 1; i <= 4; i++) {
				int lan = i;
				lam(() -> {
					ServerPlayer x = chet(A);
					double xa = tran().san().be().stream().mapToDouble(v -> v.distanceTo(x.position())).min().orElse(99);
					if (lan < 4) kiem("13", "chết lần " + lan + " thì đứng dậy ở bệ, đánh tiếp", x.level() == tran().w() && xa < 1.5 && x.gameMode() == GameType.SURVIVAL, "cách bệ " + so(xa) + ", " + x.gameMode());
					else kiem("13", "chết lần 4 thì chuyển sang xem", x.level() == tran().w() && x.isSpectator() && HoSo.docSo(x, "raid2.xem") == GameType.SURVIVAL.getId() + 1, x.gameMode() + ", nhớ kiểu cũ " + HoSo.docSo(x, "raid2.xem"));
				});
				nghi(5);
			}
			nghi(25);
			lam(() -> kiem("13", "người đang xem ở lại sân, không tính là người đứng đánh", oSan(A) && p(A).isSpectator() && tran().nguoi().size() == 1, tran().nguoi().size() + " người đứng"));
			toiNghi(1);
			moDot(true);
			lam(() -> s.setDifficulty(Difficulty.PEACEFUL, true));
			int[] luc = {0};
			doi("Yên bình giữa trận thì trận dừng", 60, () -> ++luc[0] > 0 && kq != null);
			lam(() -> {
				kiem("17", "chuyển sang Yên bình thì trận dừng kiểu rút lui", kq == KetQua.RUT, kq + " sau " + luc[0] + " tick");
				for (String ten : List.of(A, B)) kiemPhan("17", "Yên bình, " + ten + " giữ phần của đợt đã xong", p(ten), KetQua.RUT, 1);
				kiem("13", "trận ngã ngũ thì người đang xem được trả kiểu chơi cũ", p(A).gameMode() == GameType.SURVIVAL && HoSo.docSo(p(A), "raid2.xem") == 0, p(A).gameMode() + ", nhớ " + HoSo.docSo(p(A), "raid2.xem"));
			});
			veNha();
			lam(() -> {
				log.tuChoi = "";
				boolean moA = MoRaid.mo.mo(p(A), 1), moMay = MoRaid.mo.mo(null, 1); // gọi từ console thì câu từ chối ra log, đọc được
				kiem("17", "đang Yên bình thì không mở được trận, có nói lý do", !moA && !moMay && log.tuChoi.contains("Yên bình"), log.tuChoi);
			});
		}

		// ---------- 14, 15, 16, 20 (góp đủ rồi rời) ----------
		private void congSu() {
			Map<BlockPos, BlockState> chup = new HashMap<>();
			List<String> lech = new ArrayList<>();
			List<BlockPos> oDat = new ArrayList<>();
			boolean[] daDon = {false};
			Mob[] m = {null};
			double[] d = new double[5];
			int[] n = new int[4];
			lam(() -> {
				log.loi.clear();
				HoSo.ghiChu(p(A), HuanCong.MANG, THAP);
				HoSo.ghiSo(p(A), "raid2.co." + THAP, 1);
				khiBatDau = () -> chupSan(chup);
				khiDon = () -> {
					daDon[0] = true;
					chup.forEach((o, cu) -> {
						BlockState nay = tran().w().getBlockState(o);
						if (!nay.equals(cu)) lech.add(o.toShortString() + ": " + cu + " thành " + nay);
					});
				};
			});
			moTran(3, 2, false, false, "di");
			moDot(true);
			// lõi phụ
			doi("lõi phụ mọc", 80, () -> LoiThanh.loi(tran()) != null && LoiThanh.loi(tran()).moc);
			lam(() -> {
				LoiThanh.Loi l = LoiThanh.loi(tran());
				dich(p(A), cho(-8, 0), 0);
				dich(p(B), cho(-8, 4), 0);
				d[0] = l.mau;
				n[0] = Nhip2.tick();
				m[0] = tha(XAC, l.cho.add(1.3, 0, 0), 400, true);
			});
			doi("quái đập lõi phụ", 80, () -> LoiThanh.loi(tran()).mau <= d[0] - 3);
			lam(() -> {
				double con = LoiThanh.loi(tran()).mau;
				kiem("14", "tầng 3 có lõi phụ và quái đứng sát thì đập lõi", tran().tang() == 3 && con > 0 && con < d[0], so(d[0]) + " còn " + so(con) + " sau " + (Nhip2.tick() - n[0]) + " tick");
				m[0].kill(tran().w());
			});
			// 16: tháp nỏ quân nhu
			nghi(5);
			lam(() -> {
				dich(p(A), cho(0, 6), 0);
				LenhChoi.chay(p(A), "quannhu dung");
				kiem("16", "chưa có quái thì không dựng và không mất món", HuanCong.so(tran()).thap.isEmpty() && HoSo.docSo(p(A), "raid2.co." + THAP) == 1, "còn " + HoSo.docSo(p(A), "raid2.co." + THAP));
				m[0] = tha(XAC, cho(4, 6), 200, true);
				d[1] = d[4] = m[0].getHealth(); // tầng 3 nhân máu quái nên không phải 200
				n[1] = tran().diem(p(A).getUUID()).ha;
				n[2] = Nhip2.tick();
				LenhChoi.chay(p(A), "quannhu dung");
				List<HuanCong.Thap> ds = HuanCong.so(tran()).thap;
				if (ds.isEmpty()) throw new IllegalStateException("không dựng được tháp nỏ ở " + p(A).blockPosition().toShortString());
				oDat.add(ds.getFirst().o);
				oDat.add(ds.getFirst().o.above());
				kiem("16", "có quái thì dựng được tháp, tốn một món", !tran().w().getBlockState(oDat.getFirst()).isAir() && HoSo.docSo(p(A), "raid2.co." + THAP) == 0,
					tran().w().getBlockState(oDat.getFirst()) + ", còn " + HoSo.docSo(p(A), "raid2.co." + THAP) + " món");
			});
			doi("tháp bắn trúng hai mũi", 120, () -> {
				if (m[0].getHealth() < d[1] - 0.01) {
					n[3]++;
					d[1] = m[0].getHealth();
				}
				return n[3] >= 2;
			});
			lam(() -> {
				kiem("16", "tháp tự bắn làm quái mất máu", m[0].getHealth() < d[4], so(d[4]) + " còn " + so(m[0].getHealth()) + " sau " + (Nhip2.tick() - n[2]) + " tick");
				m[0].setHealth(1);
			});
			doi("tháp hạ quái", 80, () -> !m[0].isAlive());
			lam(() -> kiem("16", "mạng tháp hạ tính cho người dựng", tran().diem(p(A).getUUID()).ha == n[1] + 1, n[1] + " thành " + tran().diem(p(A).getUUID()).ha));
			toiNghi(1);
			lam(() -> kiem("16", "hết đợt thì tháp biến mất, ô như cũ", oDat.size() == 2 && oDat.stream().allMatch(o -> tran().w().getBlockState(o).equals(chup.get(o)) && !KhoiTam.la(tran().w(), o)), oDat.stream().map(o -> tran().w().getBlockState(o)).toList()));
			moDot(true);
			// 14: sáu loại công sự
			lam(() -> {
				CongSu.Kho k = CongSu.kho(tran());
				k.diem = 400;
				dich(p(B), cho(0, 0), 0);
				List<Vec3> moc = new ArrayList<>(List.of(cho(0, 0), LoiThanh.loi(tran()).cho));
				List<String> daDung = new ArrayList<>();
				for (CongSu.Loai l : CongSu.Loai.values()) {
					boolean nuoc = l == CongSu.Loai.GAI;
					int cu = k.cai.size();
					for (Vec3 dung : choDung(nuoc, moc)) {
						if (!datCongSu(l.ngan, dung, 0)) continue;
						moc.add(dung.add(0, 0, 2));
						break;
					}
					if (k.cai.size() == cu + 1) daDung.add(l.ngan + " " + k.cai.getLast().o.size() + " ô");
				}
				CongSu.Cai gai = k.cai.stream().filter(c -> c.loai == CongSu.Loai.GAI).findFirst().orElse(null);
				long uot = gai == null ? 0 : gai.o.stream().filter(o -> chup.containsKey(o) && chup.get(o).getFluidState().is(FluidTags.WATER)).count();
				int gia = k.cai.stream().mapToInt(c -> c.gia).sum();
				kiem("14", "dựng đủ sáu loại bằng /congsu, trừ đúng giá", k.cai.size() == 6 && k.diem == 400 - gia, daDung + ", tốn " + (400 - k.diem) + "/" + gia + " điểm");
				if (uot == 0) boQua("14", "không tìm được chỗ nước cạn cho bẫy gai, bẫy đang nằm trên nền khô");
				else ghiChu("14", "bẫy gai có " + uot + " ô nằm trong nước");
				CongSu.Cai tuong = k.cai.stream().filter(c -> c.loai == CongSu.Loai.TUONG).findFirst().orElseThrow();
				d[2] = tuong.mau;
				m[0] = tha(XAC, tuong.cho.add(0, 0, 1.2), 1000, true);
			});
			nghi(70); // công sự bị đập mỗi 20 tick
			lam(() -> {
				double con = CongSu.kho(tran()).cai.stream().filter(c -> c.loai == CongSu.Loai.TUONG).mapToDouble(c -> c.mau).sum();
				kiem("14", "quái đứng sát thì đập công sự", con > 0 && con < d[2], "tường " + so(d[2]) + " còn " + so(con) + " sau 70 tick");
			});
			// 15: sát cửa, sát bệ
			lam(() -> {
				Vec3 tam = tran().san().tam(), cua = tran().san().cua().getFirst(), be = tran().san().be().getFirst();
				for (var x : List.of(Map.entry("cửa quái ra", cua), Map.entry("bệ đứng dậy", be))) {
					Vec3 v = x.getValue();
					CongSu.Kho k = CongSu.kho(tran());
					int diem = k.diem, h = Math.abs(v.x - tam.x) >= 2 ? v.x > tam.x ? 1 : -1 : 0;
					// đứng phía trong sân nhìn ra: ô mọc trước mặt hai bước rơi đúng chỗ v
					Vec3 dung = h != 0 ? v.add(-2 * h, 0, 0) : v.add(0, 0, v.z > tam.z ? -2 : 2);
					float yaw = h > 0 ? -90 : h < 0 ? 90 : v.z > tam.z ? 0 : 180;
					boolean no = datCongSu("no", dung, yaw);
					kiem("15", "tháp nỏ sát " + x.getKey() + " bị từ chối, không mất điểm", !no && k.diem == diem, k.cai.size() + " cái, " + k.diem + " điểm");
					boolean gai = datCongSu("gai", dung, yaw);
					ghiChu("15", "cùng chỗ ấy bẫy gai " + (gai ? "vẫn dựng được, vậy lý do từ chối là luật sát cửa, sát bệ chứ không phải nền" : "cũng không dựng được"));
					int buoc = 0;
					for (int i = 4; i <= 12 && buoc == 0; i++) if (datCongSu("no", h != 0 ? v.add(-(i + 2) * h, 0, 0) : v.add(0, 0, v.z > tam.z ? -(i + 2) : i + 2), yaw)) buoc = i;
					kiem("15", "cách " + x.getKey() + " vài bước thì dựng được", buoc > 0, buoc > 0 ? "cách " + buoc + " khối" : "không chỗ nào từ 4 tới 12 khối");
				}
			});
			nghi(30);
			// 20: góp đủ rồi rời
			lam(() -> {
				boolean trung = GayDon.don(p(B), m[0], 300);
				UUID a = p(A).getUUID(), bb = p(B).getUUID();
				d[3] = MayTrang.cong(tran().diem(bb));
				double tb = (d[3] + MayTrang.cong(tran().diem(a))) / 2;
				ghiChu("20", B + " đánh " + (trung ? "trúng" : "trượt") + ", góp " + so(d[3]) + ", mức trung bình của đội " + so(tb));
				canThay.add(B);
				thoat(B);
			});
			doi(B + " rời máy chủ", 60, () -> tim(B) == null);
			nghi(5);
			toiHet(KetQua.THANG);
			lam(() -> {
				UUID bb = hoSoSo.keySet().stream().filter(u -> !u.equals(p(A).getUUID())).findFirst().orElseThrow();
				Map<String, Long> co = RuongRaid.xem(SoTG.so(RuongRaid.SO), bb, Ruong.DOI);
				kiem("20", "góp từ 20 % mức trung bình rồi rời trận vẫn có phần", kq == KetQua.THANG && d[3] > 0 && !co.isEmpty(), kq + ", rương cả đội của " + B + ": " + co);
				xoaRuong(bb);
				oDat.clear();
				CongSu.kho(tran()).cai.forEach(c -> oDat.addAll(c.o));
				oDat.addAll(LoiThanh.loi(tran()).o);
				lech.clear();
			});
			veNha();
			lam(() -> {
				long conTam = oDat.stream().filter(o -> KhoiTam.la(tran().w(), o)).count();
				kiem("14", "hết trận thì mọi ô công sự và lõi trả về như cũ, kể cả trong nước", daDon[0] && !oDat.isEmpty() && lech.isEmpty() && conTam == 0,
					oDat.size() + " ô đã đặt, " + chup.size() + " ô đã so, lệch " + lech.size() + " " + lech.stream().limit(4).toList());
				kiem("14", "log không có lỗi trong cả trận", log.loi.isEmpty(), log.loi.size() + " lỗi " + log.loi.stream().limit(3).toList());
			});
		}

		private void chupSan(Map<BlockPos, BlockState> chup) {
			ServerLevel w = tran().w();
			BlockPos tam = BlockPos.containing(tran().san().tam());
			for (BlockPos o : BlockPos.betweenClosed(tam.offset(-45, -3, -45), tam.offset(45, 4, 45))) chup.put(o.immutable(), w.getBlockState(o));
		}

		/** Gõ /congsu tại chỗ ấy; true khi có thêm một công sự. */
		private boolean datCongSu(String loai, Vec3 dung, float huong) {
			CongSu.Kho k = CongSu.kho(tran());
			int cu = k.dem;
			dich(p(A), dung, huong);
			LenhChoi.chay(p(A), "congsu " + loai);
			return k.dem == cu + 1;
		}

		/** Các chỗ đứng mà hai bước về phía nam là nền trống (khô, hoặc cả vuông 3x3 là nước cạn), cách mọi mốc đủ xa để công sự không ảnh hưởng nhau. */
		private List<Vec3> choDung(boolean nuoc, List<Vec3> moc) {
			ServerLevel w = tran().w();
			Vec3 tam = tran().san().tam();
			List<Vec3> ra = new ArrayList<>();
			for (int r = 6; r <= 24; r += 2) for (int x = -r; x <= r; x += 2) for (int z = -r; z <= r; z += 2) {
				if (Math.max(Math.abs(x), Math.abs(z)) != r) continue;
				Vec3 dich = tam.add(x, 0, z);
				if (moc.stream().anyMatch(v -> CongSu.ngang(v, dich) < 7)) continue;
				BlockPos o = CongSu.san(w, BlockPos.containing(dich));
				if (o == null || !w.getBlockState(o.above()).isAir()) continue;
				boolean hop = true;
				for (int i = -1; i <= 1 && hop; i++) for (int j = -1; j <= 1 && hop; j++) {
					BlockPos q = CongSu.san(w, BlockPos.containing(dich.add(i, 0, j)));
					hop = q != null && w.getFluidState(q).is(FluidTags.WATER) == nuoc;
				}
				if (hop) ra.add(dich.add(0, 0, -2));
			}
			return ra;
		}

		// ---------- 24, 21 (hai người), 18 (rút) ----------
		private void phuocVaRut() {
			double[] mau = new double[2];
			mangBua();
			lam(() -> mau[0] = p(A).getMaxHealth());
			moTran(1, 5, false, true, "di");
			lam(() -> kiem("24", "vừa vào sân, chưa chọn phước thì máu tối đa như ngoài sân", p(A).getMaxHealth() == mau[0], so(mau[0]) + " và " + so(p(A).getMaxHealth())));
			moDot(true);
			gucVaDay("khi có hai người");
			toiNghi(1);
			chonPhuoc("ph_tim_lon");
			nghi(12);
			lam(() -> {
				double them = phanPhuoc(p(A), Attributes.MAX_HEALTH, "mau_them");
				kiem("24", "chọn «Tim Lớn» thì thêm ba tim tối đa", them == 6 && p(A).getMaxHealth() >= mau[0] + 5.99, so(mau[0]) + " thành " + so(p(A).getMaxHealth()) + ", phần cộng " + so(them));
			});
			moDot(false);
			toiNghi(2);
			chonPhuoc("ph_nanh_sac");
			lam(() -> {
				var co = PhuocLuat.cua(tran(), p(A).getUUID()).co;
				PhuocLuat.Muc nanh = PhuocLuat.doc(MoRaid.muc("ph_nanh_sac"));
				kiem("24", "có một «Nanh Sắc» thì vẫn được mời lần nữa", PhuocLuat.conNhan(nanh, co), Collections.frequency(co, nanh) + " lần, đòn đánh nhân " + so(PhuocLuat.gay(co, PhuocLuat.Tinh.THUONG)));
			});
			moDot(false);
			toiNghi(3);
			chonPhuoc("ph_nanh_sac");
			lam(() -> {
				var co = PhuocLuat.cua(tran(), p(A).getUUID()).co;
				PhuocLuat.Muc nanh = PhuocLuat.doc(MoRaid.muc("ph_nanh_sac"));
				List<PhuocLuat.Muc> kho = PhuocLuat.kho(Kho2.tatCa("raid").values());
				Random r = new Random(24);
				int gap = 0, gapKhiMot = 0;
				for (int i = 0; i < 400; i++) {
					if (PhuocLuat.rut(kho, co, 2, false, r).contains(nanh)) gap++;
					if (PhuocLuat.rut(kho, List.of(nanh), 2, false, r).contains(nanh)) gapKhiMot++;
				}
				kiem("24", "«Nanh Sắc» chồng hai lần là hết, không mời lần ba", Collections.frequency(co, nanh) == 2 && gap == 0 && gapKhiMot > 0,
					"đang giữ " + Collections.frequency(co, nanh) + ", 400 lượt rút gặp " + gap + ", nếu mới giữ một thì gặp " + gapKhiMot + ", đòn đánh nhân " + so(PhuocLuat.gay(co, PhuocLuat.Tinh.THUONG)));
				LenhChoi.chay(p(A), "rutraid");
				kiem("18", "một trong hai người bấm rút thì trận chưa dừng", kq == null && RuongRaid.ghi(tran()).phieu.size() == 1, RuongRaid.ghi(tran()).phieu.size() + " phiếu");
				LenhChoi.chay(p(B), "rutraid");
				kiem("18", "đủ quá nửa thì rút", kq == KetQua.RUT, kq);
				for (String ten : List.of(A, B)) kiemPhan("18", "rút lui sau đợt 3, phần của " + ten, p(ten), KetQua.RUT, 3);
			});
			veNha();
			lam(() -> {
				ServerPlayer x = p(A);
				List<String> sot = new ArrayList<>();
				for (var e : Map.of("mau", Attributes.MAX_HEALTH, "mau_them", Attributes.MAX_HEALTH, "giap", Attributes.ARMOR, "toc", Attributes.MOVEMENT_SPEED, "toc_danh", Attributes.ATTACK_SPEED,
					"lui", Attributes.KNOCKBACK_RESISTANCE).entrySet()) for (String ten : List.of(A, B)) if (phanPhuoc(p(ten), e.getValue(), e.getKey()) != 0) sot.add(ten + " " + e.getKey());
				kiem("24", "hết trận thì máu tối đa về số gốc, không sót chỉ số nào", x.getMaxHealth() == mau[0] && x.getHealth() <= mau[0] && sot.isEmpty(), so(x.getMaxHealth()) + " (gốc " + so(mau[0]) + "), sót " + sot);
			});
		}

		private static double phanPhuoc(ServerPlayer x, Holder<Attribute> loai, String khoa) {
			var a = x.getAttribute(loai);
			var m = a == null ? null : a.getModifier(Identifier.fromNamespaceAndPath("the-darkness", "raid2_phuoc_" + khoa));
			return m == null ? 0 : m.amount();
		}

		/** Bảng mời là ngẫu nhiên nên bài đặt sẵn một món vào bảng, rồi chọn bằng đúng nút người chơi bấm. */
		private void chonPhuoc(String ma) {
			lam(() -> {
				PhuocLuat.Nguoi n = PhuocLuat.cua(tran(), p(A).getUUID());
				if (n == null || n.moi.isEmpty()) throw new IllegalStateException("giờ nghỉ mà không có bảng phước");
				int moi = n.moi.size(), cu = n.co.size();
				PhuocLuat.Muc muc = PhuocLuat.doc(MoRaid.muc(ma));
				n.moi = List.of(muc);
				LenhChoi.chay(p(A), "phuoc");
				bam(p(A), "raid2.phuoc", "chon:" + n.dot + ":0");
				kiem("24", "bấm Lấy thì nhận «" + muc.ten() + "»", n.co.size() == cu + 1 && n.co.contains(muc) && n.moi.isEmpty(), "bảng thật mời " + moi + " món, đang giữ " + n.co.stream().map(PhuocLuat.Muc::ten).toList());
			});
			nghi(5);
		}

		private static void bam(ServerPlayer x, String man, String nut) {
			LenhChoi.chay(x, "dq bam " + man + " " + nut);
		}

		// ---------- 21 ----------
		private void mangBua() {
			lam(() -> {
				HoSo.ghiChu(p(A), HuanCong.MANG, BUA);
				HoSo.ghiSo(p(A), "raid2.co." + BUA, 1);
			});
		}

		private void gucVaDay(String khi) {
			int[] luc = {0};
			lam(() -> {
				ServerPlayer x = p(A);
				dich(x, cho(3, 3), 0);
				Mob m = tha(XAC, cho(3, 5), 200, true);
				x.removeAllEffects();
				x.setHealth(1);
				b.lenh("damage " + A + " 100 minecraft:mob_attack by " + m.getStringUUID());
				boolean guc = Guc.dangGuc(x);
				kiem("21", "quái đánh gục người mang bùa, " + khi, guc, "máu " + so(x.getHealth()) + ", còn sống " + x.isAlive());
				if (!guc && !Guc.ep(x, true)) throw new IllegalStateException("không làm người giả gục được");
				m.kill(tran().w());
				luc[0] = Nhip2.tick();
			});
			doi("bùa kéo dậy " + khi, 60, () -> !Guc.dangGuc(p(A)));
			lam(() -> {
				int mat = Nhip2.tick() - luc[0];
				ServerPlayer x = p(A);
				kiem("21", "bùa kéo dậy " + khi + " sau nửa tới một giây, ít nhất 5 tim, tốn một bùa", mat >= 8 && mat <= 24 && x.getHealth() >= 10 && HoSo.docSo(x, "raid2.co." + BUA) == 0,
					mat + " tick, máu " + so(x.getHealth()) + ", còn " + HoSo.docSo(x, "raid2.co." + BUA) + " bùa");
			});
		}

		private void buaVaGiaoKeo() {
			long[] than = {0};
			mangBua();
			moTran(1, 5, true, false, "sau");
			moDot(false);
			toiNghi(1);
			moDot(false);
			toiNghi(2);
			nghi(3);
			lam(() -> {
				NgaRe.Bau bau = NgaRe.trang(tran()).bau;
				JsonObject o = MoRaid.muc("nr_dung_vung");
				if (bau == null || o == null) throw new IllegalStateException("nghỉ sau đợt 2 mà không có ngã rẽ");
				bau.cua.set(0, NgaRe.Nga.doc("nr_dung_vung", o)); // cửa mời là ngẫu nhiên: đặt giao kèo vào ô đầu
				ManHinh.mo(p(A), "ngare");
				bam(p(A), "ngare", "d2.c0");
			});
			doi("bầu xong ngã rẽ", 60, () -> NgaRe.trang(tran()).bau == null);
			moDot(true);
			lam(() -> {
				NgaRe.Trang tr = NgaRe.trang(tran());
				if (tr.dang == null || !tr.dang.khongGuc()) throw new IllegalStateException("đợt 3 không chạy giao kèo không ai gục");
				kiem("21", "trong sân chỉ có một người", tran().nguoi().size() == 1 && !tr.guc, tran().nguoi().size() + " người, giao kèo " + tr.dang.ten());
				than[0] = NguyenLieu.co(p(A), "than_hon");
			});
			gucVaDay("khi một mình");
			lam(() -> kiem("21", "có người gục thì giao kèo đứt, dù bùa kéo dậy ngay", NgaRe.trang(tran()).guc, "đã đứt: " + NgaRe.trang(tran()).guc));
			toiNghi(3);
			lam(() -> kiem("21", "giao kèo đứt thì không có quà ngã rẽ", NguyenLieu.co(p(A), "than_hon") == than[0], "Than Hồn " + than[0] + " và " + NguyenLieu.co(p(A), "than_hon")));
		}

		// ---------- 18 (thua), 13 (thoát lúc đang xem) ----------
		private void thuaCaDoi() {
			moTran(1, 4, false, false, "di");
			moDot(false);
			toiNghi(1);
			moDot(false);
			toiNghi(2);
			moDot(true);
			for (int i = 0; i < 4; i++) {
				lam(() -> {
					chet(A);
					chet(B);
				});
				nghi(3);
			}
			lam(() -> {
				kiem("13", "cả hai hết lượt thì cùng ngồi xem", p(A).isSpectator() && p(B).isSpectator() && tran().nguoi().isEmpty(), p(A).gameMode() + ", " + p(B).gameMode());
				thoat(B);
			});
			doi(B + " thoát lúc đang xem", 60, () -> tim(B) == null);
			lam(() -> {
				tran().may.nhip(MayTrang.VANG); // tua phút chờ khi sân không còn ai đứng
				kiem("18", "sân không còn ai đứng đủ một phút thì thua", kq == KetQua.THUA, kq);
				kiemPhan("18", "thua sau khi dọn hai đợt, phần của " + A, p(A), KetQua.THUA, 2);
				UUID bb = hoSoSo.keySet().stream().filter(u -> !u.equals(p(A).getUUID())).findFirst().orElseThrow();
				Map<String, Long> co = RuongRaid.xem(SoTG.so(RuongRaid.SO), bb, Ruong.DOI);
				ghiChu("18", B + " đã thoát và chưa góp gì nên rương cả đội có " + co);
			});
			veNha();
			lam(() -> {
				Vec3 be = tran().san().be().getFirst();
				canThay.remove(B);
				// người thật vào lại đứng đúng chỗ và kiểu chơi lúc thoát; Carpet thì phải nói rõ trong lệnh
				b.lenh("player " + B + " spawn at " + be.x + " " + be.y + " " + be.z + " facing 0 0 in " + MoiVao.CHIEU_SAN + " in spectator");
			});
			doi(B + " vào lại", 200, () -> tim(B) != null);
			int[] n = {0};
			doi(B + " được đưa về và trả kiểu chơi", 400, () -> ++n[0] > 0 && !oSan(B) && HoSo.docSo(p(B), "raid2.xem") == 0);
			lam(() -> kiem("13", "thoát lúc đang xem, vào lại khi trận đã xong thì về chỗ cũ với kiểu chơi cũ", p(B).gameMode() == GameType.SURVIVAL, p(B).gameMode() + " ở " + p(B).level().dimension().identifier() + " sau " + n[0] + " tick"));
		}

		// ---------- 20, 18 (thắng, mở rương) ----------
		private void thangVaRuong() {
			Mob[] m = {null};
			double[] d = new double[2];
			moTran(1, 3, false, false, "guc");
			moDot(true);
			lam(() -> {
				kiem("20", B + " nhận lời mà không ở trong sân", (tim(B) == null || tran().doi().size() == 2) && !oSan(B), tran().doi().size() + " tên, " + tran().nguoi().size() + " người trong sân");
				dich(p(A), cho(3, 3), 0);
				p(A).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
				m[0] = tha(XAC, cho(3, 5), 1000, true);
			});
			for (String cach : List.of("đánh thường", "lệnh damage", "chiêu")) {
				nghi(25);
				lam(() -> {
					ServerPlayer x = p(A);
					d[0] = tran().diem(x.getUUID()).gay;
					d[1] = m[0].getHealth();
					x.lookAt(EntityAnchorArgument.Anchor.EYES, m[0].getEyePosition());
					switch (cach) {
						case "đánh thường" -> x.attack(m[0]);
						case "chiêu" -> GayDon.don(x, m[0], 20);
						default -> b.lenh("damage " + m[0].getStringUUID() + " 10 minecraft:player_attack by " + A);
					}
					double cong = tran().diem(x.getUUID()).gay - d[0], mat = d[1] - m[0].getHealth();
					kiem("20", "đòn " + cach + " chỉ tính công một lần", mat > 0 && Math.abs(cong / mat - 1) < 0.1, "quái mất " + so(mat) + ", công ghi " + so(cong));
				});
			}
			toiNghi(1);
			moDot(false);
			toiNghi(2);
			moDot(false);
			toiHet(KetQua.THANG);
			lam(() -> {
				kiemPhan("18", "thắng trọn ba đợt, phần của " + A, p(A), KetQua.THANG, 3);
				UUID bb = hoSoSo.keySet().stream().filter(u -> !u.equals(p(A).getUUID())).findFirst().orElseThrow();
				kiem("20", "nhận lời mà không vào sân thì không có phần", !SoTG.so(RuongRaid.SO).has(bb.toString()), "trong sổ rương: " + SoTG.so(RuongRaid.SO).get(bb.toString()));
			});
			veNha();
			for (Ruong r : List.of(Ruong.CONG, Ruong.THU, Ruong.TRO)) moRuong(r);
			tuiDay();
		}

		private void moRuong(Ruong r) {
			Map<String, Long> co = new LinkedHashMap<>(), truoc = new LinkedHashMap<>();
			lam(() -> {
				ServerPlayer x = p(A);
				co.putAll(RuongRaid.xem(SoTG.so(RuongRaid.SO), x.getUUID(), r));
				if (co.isEmpty()) {
					ghiChu("18", r.ten + " lượt này trống, không có gì để mở");
					return;
				}
				co.keySet().forEach(ma -> truoc.put(ma, dem(x, ma)));
				LenhChoi.chay(x, "so " + RuongRaid.TRANG);
				bam(x, "so2." + RuongRaid.TRANG, r.khoa);
			});
			nghi(25);
			lam(() -> {
				if (co.isEmpty()) return;
				ServerPlayer x = p(A);
				bam(x, "so2." + RuongRaid.TRANG, r.khoa); // bấm thêm lần nữa
				Map<String, Long> duoc = new LinkedHashMap<>();
				co.keySet().forEach(ma -> duoc.put(ma, dem(x, ma) - truoc.get(ma)));
				kiem("18", "mở " + r.ten + " trong Sổ thì nhận đúng, bấm hai lần không nhận hai lần", duoc.equals(co) && RuongRaid.xem(SoTG.so(RuongRaid.SO), x.getUUID(), r).isEmpty(), "sổ ghi " + co + ", nhận " + duoc);
			});
			nghi(20);
		}

		/** Rương Cả đội mở lúc túi đầy: nguyên liệu vào hồ sơ ngay, món thành nợ rồi trả đủ một lần. */
		private void tuiDay() {
			long[] n = new long[3];
			lam(() -> {
				ServerPlayer x = p(A);
				x.getInventory().clearContent();
				for (int i = 0; i < 36; i++) x.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
				Map<String, Long> co = RuongRaid.xem(SoTG.so(RuongRaid.SO), x.getUUID(), Ruong.DOI);
				n[0] = co.getOrDefault(KIM, 0L);
				n[1] = dem(x, TRO);
				n[2] = co.getOrDefault(TRO, 0L);
				LenhChoi.chay(x, "so " + RuongRaid.TRANG);
				bam(x, "so2." + RuongRaid.TRANG, Ruong.DOI.khoa);
				kiem("18", "mở rương lúc túi đầy thì món thành nợ, nguyên liệu vẫn vào hồ sơ", n[0] > 0 && dem(x, KIM) == 0 && Qua2.soNo(x.getUUID()) == 1 && dem(x, TRO) == n[1] + n[2],
					"sổ ghi " + co + ", nợ " + Qua2.soNo(x.getUUID()) + " món, Tro Canh thêm " + (dem(x, TRO) - n[1]));
				x.getInventory().setItem(5, ItemStack.EMPTY);
			});
			doi("dọn một ô thì trả nợ", 160, () -> dem(p(A), KIM) > 0);
			nghi(120);
			lam(() -> kiem("18", "nợ trả đủ và chỉ một lần", dem(p(A), KIM) == n[0] && Qua2.soNo(p(A).getUUID()) == 0, dem(p(A), KIM) + "/" + n[0] + " kim cương, còn nợ " + Qua2.soNo(p(A).getUUID())));
		}

		private static long dem(ServerPlayer x, String ma) {
			if (ma.startsWith("nl:")) return NguyenLieu.co(x, ma.substring(3));
			Item mon = BuiltInRegistries.ITEM.getValue(Identifier.parse(ma));
			return x.getInventory().getNonEquipmentItems().stream().filter(i -> i.is(mon)).mapToLong(ItemStack::getCount).sum();
		}

		/** So phần Rương Cả đội trong sổ với công thức: đợt đã qua, tầng, phần được giữ, hệ số nguyên liệu của người ấy. */
		private void kiemPhan(String dong, String y, ServerPlayer x, KetQua can, int daQua) {
			RuongRaid.Cau c = RuongRaid.doc(Kho2.mot("coche", "bon_ruong_chien_loi_pham"), Kho2.mot("coche", "rut_lui_giu_phan"));
			Map<String, Long> co = RuongRaid.xem(SoTG.so(RuongRaid.SO), x.getUUID(), Ruong.DOI);
			double giuLai = RuongRaid.phanGiu(can, c), he = heSo.getOrDefault(x.getUUID(), 1.0);
			boolean dung = kq == can && !co.isEmpty();
			Map<String, String> doi = new LinkedHashMap<>();
			for (var e : c.qua().get(Ruong.DOI).entrySet()) {
				double goc = Math.ceil(RuongRaid.luong(e.getValue(), daQua, tran().tang(), giuLai) - 1e-9), nhan = e.getKey().startsWith("nl:") ? goc * he : goc;
				long duoc = co.getOrDefault(e.getKey(), 0L);
				dung &= duoc >= Math.floor(nhan) && duoc <= Math.ceil(nhan);
				doi.put(e.getKey(), duoc + "/" + so(nhan));
			}
			kiem(dong, y + " đúng công thức, giữ " + Math.round(giuLai * 100) + " %", dung, kq + ", " + daQua + " đợt, được/tính " + doi);
		}

		// ---------- 22, 23 ----------
		/** Cờ được bốc ngẫu nhiên trong số chưa dùng: đánh dấu mọi cờ khác là đã dùng để chỉ còn cờ cần thử. */
		private void chonCo(String ma) {
			TuongDich.TrangThai x = TuongDich.co(tran());
			if (x == null) throw new IllegalStateException("trận không có phần tướng");
			x.daDung.clear();
			x.daDung.addAll(TuongDich.LUAT);
			x.daDung.remove(ma);
		}

		private void doiPhong(String ma, Mob[] tuong) {
			doi("phong tướng mang " + ma, 160, () -> {
				p(A).setHealth(p(A).getMaxHealth());
				return TuongDich.co(tran()).luat != null;
			});
			lam(() -> {
				TuongDich.TrangThai x = TuongDich.co(tran());
				if (x.tuong != tuong[0] || !x.luat.ma().equals(ma)) throw new IllegalStateException("phong nhầm: " + x.luat.ma() + ", " + x.tuong);
			});
		}

		private static boolean conCo(Mob m) {
			return m.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof BannerItem;
		}

		private static String ten(Mob m) {
			return m.getCustomName() == null ? "" : m.getCustomName().getString();
		}

		private void tuongVaCo() {
			moTran(1, 5, false, false, "sau");
			moDot(false);
			toiNghi(1);
			vungDoc();
			toiNghi(2);
			khungBay();
			toiNghi(3);
			khatMau();
			doiXac();
		}

		private void vungDoc() {
			Mob[] m = new Mob[2];
			List<Integer> luc = new ArrayList<>();
			double[] mau = {0, 99};
			int[] n = {0};
			moDot(true);
			lam(() -> {
				chonCo("tg_vung_doc");
				dich(p(A), cho(-4, -4), 0);
				m[0] = tha(XAC, cho(6, 6), 400, true);
				m[1] = tha(XAC, cho(8, 6), 60, true);
			});
			doiPhong("tg_vung_doc", m);
			lam(() -> {
				ServerPlayer x = p(A);
				x.getFoodData().setFoodLevel(10); // đủ no thì tự hồi máu, số đo sẽ lẫn
				x.getFoodData().setSaturation(0);
				x.setHealth(6);
				mau[0] = 6;
				m[1].teleportTo(x.getX(), x.getY(), x.getZ());
				m[1].kill(tran().w());
				if (TuongDich.co(tran()).vung.size() != 1) throw new IllegalStateException("hạ lính mà không có vũng độc");
			});
			doi("đứng yên trong vũng", 190, () -> {
				double nay = p(A).getHealth();
				if (nay < mau[0] - 0.01) luc.add(n[0]);
				mau[0] = nay;
				mau[1] = Math.min(mau[1], nay);
				return ++n[0] >= 170;
			});
			lam(() -> {
				List<Integer> cach = new ArrayList<>();
				for (int i = 1; i < luc.size(); i++) cach.add(luc.get(i) - luc.get(i - 1));
				kiem("23", "Cờ Vũng Độc: đứng yên thì mất máu đều mỗi 1,25 giây", cach.size() >= 3 && cach.stream().allMatch(c -> Math.abs(c - 25) <= 5), "mất máu " + luc.size() + " lần, cách nhau " + cach + " tick");
				kiem("23", "Cờ Vũng Độc: không xuống dưới nửa tim", mau[1] >= 0.99 && p(A).isAlive() && !Guc.dangGuc(p(A)), "máu thấp nhất " + so(mau[1]));
				p(A).removeAllEffects();
				p(A).setHealth(p(A).getMaxHealth());
				p(A).getFoodData().setFoodLevel(20);
			});
		}

		private void khungBay() {
			Mob[] m = new Mob[3];
			List<Mob> manh = new ArrayList<>();
			Set<UUID> diDuoc = new HashSet<>();
			Map<UUID, Vec3> choCu = new HashMap<>();
			int[] n = new int[3];
			double[] xa = {0};
			moDot(true);
			lam(() -> {
				chonCo("tg_gai");
				ServerPlayer x = p(A);
				x.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1200, 4)); // bầy được phép đi lại, người thử không được gục
				dich(x, cho(-6, -6), 0);
				for (int i = 0; i < 2; i++) { // cỡ thật ngẫu nhiên, cỡ 1 thì chết không tách mảnh nên đặt cỡ 3 rồi mới đặt máu
					m[i] = tha(NHAY, cho(6 + 2 * i, 6 - 4 * i), 100, false);
					((AbstractCubeMob) m[i]).setSize(3, false);
					m[i].getAttribute(Attributes.MAX_HEALTH).setBaseValue(i == 0 ? 300 : 100);
					m[i].setHealth(m[i].getMaxHealth());
				}
				m[2] = tha(XAC, cho(2, 8), 100, false);
				ghiChu("22", "cỡ thân nhầy: tướng " + ((AbstractCubeMob) m[0]).getSize() + ", lính " + ((AbstractCubeMob) m[1]).getSize());
			});
			doiPhong("tg_gai", m);
			lam(() -> {
				m[0].kill(tran().w());
				kiem("22", "tướng ngã thì cờ đổ, cả bầy đứng khựng", TuongDich.co(tran()).luat == null && m[1].isNoAi() && m[2].isNoAi(), "lính nhầy khựng " + m[1].isNoAi() + ", xác sống khựng " + m[2].isNoAi());
				m[1].kill(tran().w()); // hạ giữa lúc khựng: mảnh con chép luôn trạng thái đứng yên
				n[0] = Nhip2.tick();
			});
			doi("thân nhầy tách mảnh và bầy đi lại", 140, () -> {
				p(A).setHealth(p(A).getMaxHealth());
				int qua = Nhip2.tick() - n[0];
				if (n[1] == 0 && !m[2].isNoAi()) n[1] = qua;
				for (Mob q : CongSu.quai(tran())) if (q instanceof AbstractCubeMob && q != m[0] && q != m[1]) {
					if (!manh.contains(q)) {
						manh.add(q);
						choCu.put(q.getUUID(), q.position());
						if (n[2] == 0) n[2] = qua;
					}
					if (!q.isNoAi()) diDuoc.add(q.getUUID());
					xa[0] = Math.max(xa[0], q.position().distanceTo(choCu.get(q.getUUID())));
				}
				return qua >= 120;
			});
			lam(() -> {
				kiem("22", "bầy khựng hai giây rồi đi lại", n[1] >= 38 && n[1] <= 43, n[1] + " tick");
				kiem("22", "mảnh tách ra lúc khựng vẫn đi được", !manh.isEmpty() && diDuoc.size() == manh.size() && xa[0] > 0.2, manh.size() + " mảnh ra ở tick " + n[2] + ", " + diDuoc.size() + " mảnh hết khựng, đi xa nhất " + so(xa[0]) + " khối");
				kiem("22", "mảnh không mang tên tướng và cờ", !manh.isEmpty() && manh.stream().noneMatch(q -> ten(q).contains("Cờ") || conCo(q)), manh.stream().map(q -> "«" + ten(q) + "»").distinct().toList());
				p(A).removeAllEffects();
			});
		}

		private void khatMau() {
			Mob[] m = kM;
			double[] d = new double[2];
			moDot(true);
			lam(() -> {
				chonCo("tg_khat_mau");
				dich(p(A), cho(-3, -3), 0);
				m[0] = tha(XAC, cho(6, 6), 300, true);
				m[1] = tha(XAC, cho(-3, -1), 100, true);
			});
			doiPhong("tg_khat_mau", m);
			lam(() -> {
				m[1].setHealth(10);
				d[0] = p(A).getHealth();
				b.lenh("damage " + A + " 4 minecraft:mob_attack by " + m[1].getStringUUID());
				double can = 10 + m[1].getMaxHealth() * 0.35;
				kiem("23", "Cờ Khát Máu: đánh trúng người thì quái lành 35 % máu", p(A).getHealth() < d[0] && Math.abs(m[1].getHealth() - can) < 0.6, "người " + so(d[0]) + " còn " + so(p(A).getHealth()) + ", quái 10 thành " + so(m[1].getHealth()) + " (tính " + so(can) + ")");
				p(A).setHealth(p(A).getMaxHealth());
			});
			nghi(15); // qua nửa giây miễn đòn của người giả, kẻo nhát kế bị game bỏ qua
			lam(() -> {
				// tướng mang máu gấp ba: mỗi nhát trúng chỉ trả 35 % máu chưa nhân, không phải 35 % của cả ba phần
				m[0].setHealth(10);
				d[0] = p(A).getHealth();
				b.lenh("damage " + A + " 4 minecraft:mob_attack by " + m[0].getStringUUID());
				double can = 10 + m[0].getMaxHealth() / (1 + TuongDich.MAU_THEM) * 0.35;
				kiem("23", "Cờ Khát Máu: tướng lành theo máu chưa nhân ba", p(A).getHealth() < d[0] && Math.abs(m[0].getHealth() - can) < 0.6, "người " + so(d[0]) + " còn " + so(p(A).getHealth()) + ", tướng 10 thành " + so(m[0].getHealth()) + " (tính " + so(can) + ", máu tối đa " + so(m[0].getMaxHealth()) + ")");
				m[0].setHealth(m[0].getMaxHealth());
				p(A).setHealth(p(A).getMaxHealth());
				p(A).setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
				p(A).lookAt(EntityAnchorArgument.Anchor.EYES, m[1].getEyePosition());
				b.lenh("player " + A + " use continuous");
			});
			nghi(25);
			lam(() -> {
				ServerPlayer x = p(A);
				if (!x.isBlocking()) {
					boQua("23", "người giả không giơ khiên được nên chưa thử phần đỡ khiên của Cờ Khát Máu");
					return;
				}
				m[1].setHealth(10);
				d[0] = x.getHealth();
				b.lenh("damage " + A + " 4 minecraft:mob_attack by " + m[1].getStringUUID());
				if (x.getHealth() < d[0]) boQua("23", "khiên không đỡ trọn đòn (máu " + so(d[0]) + " còn " + so(x.getHealth()) + ") nên phần đỡ khiên không kết luận được");
				else kiem("23", "Cờ Khát Máu: đỡ trọn bằng khiên thì quái không hồi", Math.abs(m[1].getHealth() - 10) < 0.01, "quái 10 còn " + so(m[1].getHealth()));
				b.lenh("player " + A + " stop");
			});
		}

		/** Tướng và lính của đợt Cờ Khát Máu; phần đổi xác dùng tiếp con tướng ấy. */
		private final Mob[] kM = new Mob[2];

		private void doiXac() {
			lam(() -> {
				Mob cu = kM[0];
				cu.setHealth(cu.getMaxHealth() / 2);
				ghiChu("23", "gọi thẳng hàm đổi xác của game (Mob.convertTo) thay cho 45 giây ngâm dưới nước sâu, sân này chỉ có nước cạn");
				Mob moi = cu.convertTo(EntityTypes.DROWNED, ConversionParams.single(cu, true, true), x -> { });
				if (moi == null) throw new IllegalStateException("game không cho đổi xác");
				TuongDich.TrangThai x = TuongDich.co(tran());
				double phan = moi.getHealth() / moi.getMaxHealth();
				kiem("23", "tướng đổi xác thì con mới vẫn là tướng, còn cờ", x.tuong == moi && x.luat != null && conCo(moi) && ten(moi).contains("Cờ") && Math.abs(phan - 0.5) < 0.05,
					"«" + ten(moi) + "», cờ trên đầu " + conCo(moi) + ", còn " + Math.round(phan * 100) + " % máu");
				moi.kill(tran().w());
				kiem("23", "hạ con mới thì cờ đổ", x.tuong == null && x.luat == null, "còn luật: " + (x.luat != null));
			});
		}

		// ---------- 19 ----------
		private void tatKhiConQua() {
			lam(() -> ghiChu("19", "quà trong rương do bài bỏ vào bằng đúng hàm cộng rương của trận, để biết chắc số lượng"));
			for (String khoa : List.of("so2", "raid2.ruong", "raid2")) {
				long[] n = new long[3];
				lam(() -> {
					ServerPlayer x = p(A);
					x.getInventory().clearContent();
					RuongRaid.cong(SoTG.so(RuongRaid.SO), x.getUUID(), Ruong.DOI, KIM, 3);
					RuongRaid.cong(SoTG.so(RuongRaid.SO), x.getUUID(), Ruong.CONG, TRO, 5);
					SoTG.ghi(RuongRaid.SO);
					n[0] = dem(x, KIM);
					n[1] = dem(x, TRO);
				});
				nghi(50);
				lam(() -> {
					kiem("19", "còn bật đủ thì quà nằm yên trong rương (trước khi tắt " + khoa + ")", dem(p(A), KIM) == n[0] && SoTG.so(RuongRaid.SO).has(p(A).getStringUUID()), "kim cương " + dem(p(A), KIM));
					CongTac.dat(khoa, false);
					n[2] = Nhip2.tick();
				});
				doi("tắt " + khoa + " thì quà tới tay", 80, () -> !SoTG.so(RuongRaid.SO).has(p(A).getStringUUID()));
				lam(() -> n[2] = Nhip2.tick() - n[2]);
				nghi(90);
				lam(() -> {
					ServerPlayer x = p(A);
					kiem("19", "tắt " + khoa + " thì trong khoảng 2 giây quà vào túi và hồ sơ, đúng một lần", n[2] <= 45 && dem(x, KIM) - n[0] == 3 && dem(x, TRO) - n[1] == 5,
						n[2] + " tick, kim cương +" + (dem(x, KIM) - n[0]) + ", Tro Canh +" + (dem(x, TRO) - n[1]));
					CongTac.dat(khoa, true);
				});
			}
			b.lam(() -> {
				for (String k : List.of("so2", "raid2", "raid2.ruong")) CongTac.dat(k, true);
			});
		}
	}
}
