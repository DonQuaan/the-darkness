package dqboss;

import com.google.gson.JsonObject;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.GayDon;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.ThoiQuen;
import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bài tự kiểm "boss-3" (dòng 28 tới 40 của bảng 1A), chỉ có trên máy thử: /dq20 thu boss-3.
 * Ba làn chạy song song, mỗi làn một sân kính lơ lửng và hai người giả, cùng rút việc từ một hàng: một dòng (hay một con boss của dòng) là một việc.
 * Dòng nào ném lỗi hay quá hạn thì chỉ dòng ấy dừng, vẫn dọn rồi làm dòng kế. Trận bật t.thu và t.khongChem nên boss chỉ ra đúng chiêu bài gọi.
 */
final class DlThu2C implements Goi2 {
	/** Giữa sân của làn đầu; các làn sau cách nhau CACH khối theo trục x, đủ xa để hai trận không chặn nhau. */
	private static final BlockPos GIUA = new BlockPos(-632, 200, 312);
	private static final int CACH = 160, SO_LAN = 3, NUA = 26, CAO = 14;
	/** Chín phút: cả bài phải dưới mười phút. */
	private static final int HAN = 10_800;
	private static final double MAU_NGUOI = 1000, SUC_NGUOI = 20, BUOC_DI = 4.317 / 20, CHAY_NUOC_RUT = 0.281;
	private static final int DANH_TAY = 0, BAN_TEN = 1, BAM_PHAI = 2;
	private static final List<String> CACH_CHAM = List.of("đánh tay", "bắn tên", "chuột phải");
	/** Khuôn phải tự tìm chỗ đứng, chỗ đặt vật: sân chật ép các chiêu này trước. */
	private static final Set<String> CAN_CHO = Set.of("hau_quan", "phan_than", "hien_sau_lung", "lan_troi", "loc_duoi", "lua_nuoc", "mam_hoi_mau", "bo_nhao", "lao", "day_troi", "tra_dan");
	/** Khối mà mod khác tự đặt lên sân thử: gỡ và ghi chú, không tính cho trận. */
	private static final Set<String> KHOI_MOD_KHAC = Set.of("littlejoys:fishing_spot");
	private static final List<String> SAN_CHAT = List.of("trụ 3x3", "hang rộng 5", "mép vực", "phòng cao 3", "bể rộng 7");

	private record Dong(String so, Consumer<Lan> soan) {}

	@Override
	public void dangKy() {
		BaiThu2.dang("boss-3", DlThu2C::soan);
	}

	private static void soan(BaiThu2.Bai b) {
		ServerLevel w = b.s.overworld();
		Deque<Dong> hang = new ArrayDeque<>();
		for (var e : Kho2.tatCa("boss").entrySet()) for (JsonObject c : Json2.ds(e.getValue(), "chieu"))
			if (Json2.chu(c, "modun", "").startsWith("ky_")) hang.add(new Dong("35", l -> kyTen(l, e.getKey(), Json2.chu(c, "modun", ""), Json2.chu(c, "ten", ""))));
		int soKy = hang.size();
		// hai dòng đạn dài nhất (có cả lượt chạy nước rút) làm trước, kẻo thành đuôi của một làn và đụng hạn 9 phút
		hang.addFirst(new Dong("38", l -> dan(l, "bai_trieu_quan_luong", "Đổ Bồ Chắn Lối", 2)));
		hang.addFirst(new Dong("38", l -> dan(l, "bai_trieu_phao_dai", "Nỏ Xuyên Lầu", 1)));
		hang.add(new Dong("35", DlThu2C::vetTimMach));
		hang.add(new Dong("35", DlThu2C::doiSanConDon));
		hang.add(new Dong("28", DlThu2C::khienPhan));
		hang.add(new Dong("29", l -> hoVe(l, "phe_tich_hoa_hon", true)));
		hang.add(new Dong("29", l -> hoVe(l, "rung_dam_cu_vong_canh", false)));
		hang.add(new Dong("29", l -> hoVe(l, "bien_sau_cau_gai", false)));
		hang.add(new Dong("30", DlThu2C::linhMuonVo));
		hang.add(new Dong("31", DlThu2C::oNang));
		hang.add(new Dong("32", DlThu2C::satMoc));
		hang.add(new Dong("33", DlThu2C::moiNo));
		hang.add(new Dong("34", l -> hienLai(l, "nether_lam_anh", "Dạt Sau Gáy", true)));
		hang.add(new Dong("34", l -> hienLai(l, "nether_xam_trung", "Trồi Đớp", false)));
		hang.add(new Dong("34", DlThu2C::chuSuoi));
		hang.add(new Dong("36", l -> cachCham(l, "bien_sau_do_doc", "Ấn Boong Nghiêng", "ky_bien_sau_do_doc", MdKyBienSauDoDoc.KHOA)));
		hang.add(new Dong("36", l -> cachCham(l, "bien_sau_ngan_dong", "Ấn Ngàn Dòng", "ky_bien_sau_ngan_dong", MdKyBienSauNganDong.KHOA)));
		hang.add(new Dong("37", DlThu2C::soaiAn));
		hang.add(new Dong("39", DlThu2C::doiO));
		String[][] chat = {{"nether_ky_si_dung_nham", "bien_sau_den_doi", "long_dat_loi_dong"}, {"nui_bang_trung_khe", "bai_trieu_y_quan", "the_end_doi_den"},
			{"long_dat_ganh_vom", "sa_mac_canh_cho"}, {"bai_trieu_quan_luong"}, {"bien_sau_muc_den"}};
		for (int k = 0; k < chat.length; k++) for (String ma : chat[k]) {
			int san = k;
			hang.add(new Dong("40", l -> sanChat(l, ma, san)));
		}

		hang.add(new Dong("41", DlThu2C::khongGolem));

		List<Lan> lan = new ArrayList<>();
		for (int k = 0; k < SO_LAN; k++) {
			Lan l = new Lan(b, w, GIUA.offset(CACH * k, 0, 0), hang, "ThuBoss3" + (char) ('A' + 2 * k), "ThuBoss3" + (char) ('B' + 2 * k));
			lan.add(l);
			b.don(l::donHet); // đăng ký trước goiNguoi: lúc dọn thì người giả vẫn còn đó
		}
		b.lam(() -> {
			bat(b, "nd", "nd.boss", "nd.quai");
			CongTac.dat("nd.quai", false);
			int tran = CauHinh.toiDaTran;
			b.don(() -> CauHinh.toiDaTran = tran);
			CauHinh.toiDaTran = Math.max(tran, SO_LAN);
			if (w.getDifficulty() == Difficulty.PEACEFUL) {
				b.don(() -> b.lenh("difficulty peaceful"));
				b.lenh("difficulty normal");
			}
			b.kiem("1A-35 đủ hai mươi chiêu ký tên trong dữ liệu", soKy == 20, soKy);
			Khoi2.LOG.info("[Thu] BO QUA 35: chỉ phần «có cách né thắng được». Bài đo chiêu chạy hết, không lỗi, không sót vật và số đòn trúng khi đứng yên; né thắng được hay không thì cần người chơi thật");
		});
		for (Lan l : lan) for (Nguoi n : l.nguoi) b.goiNguoi(n.ten);
		for (Lan l : lan) {
			for (int x = -Lan.CHUNK; x <= Lan.CHUNK; x++) for (int z = -Lan.CHUNK; z <= Lan.CHUNK; z++) {
				int cx = x, cz = z;
				b.lam(() -> l.ep(cx, cz)); // mỗi tick một chunk: game sinh chunk ngay trong lúc ghim
			}
			b.doi("chunk của sân " + l.nguoi.getFirst().ten, 1200, l::daNap);
		}
		for (int x = -NUA; x <= NUA; x++) {
			int cot = x;
			b.lam(() -> lan.forEach(l -> l.lat(cot)));
		}
		int[] nhip = {0};
		b.doi("ba làn làm hết việc", HAN + 100, () -> {
			boolean het = true;
			for (Lan l : lan) het &= l.nhip();
			if (!het && ++nhip[0] % 400 == 0) Khoi2.LOG.info("[Thu] đang chạy: {} giây, còn {} việc chờ", nhip[0] / 20, hang.size());
			if (!het && nhip[0] >= HAN) {
				String con = lan.stream().map(l -> l.so).collect(Collectors.joining(", ")) + "; chưa làm " + hang.stream().map(Dong::so).collect(Collectors.joining(", "));
				b.kiem("1A cả bài dưới 9 phút", false, "đang dở " + con);
				het = true;
			}
			return het;
		});
		b.lam(() -> {
			if (nhip[0] < HAN) b.kiem("1A cả bài dưới 9 phút", true, nhip[0] / 20 + " giây");
		});
	}

	/** Bật các khoá, cha trước con; lúc dọn trả lại con trước cha. */
	private static void bat(BaiThu2.Bai b, String... khoa) {
		boolean[] cu = new boolean[khoa.length];
		b.don(() -> {
			for (int i = khoa.length - 1; i >= 0; i--) CongTac.dat(khoa[i], cu[i]);
		});
		for (int i = 0; i < khoa.length; i++) {
			cu[i] = Bat.co(khoa[i]);
			CongTac.dat(khoa[i], true); // cha phải bật thì mới đọc ra trạng thái thật của con
		}
	}

	private static void ghi(String so, String chu) {
		Khoi2.LOG.info("[Thu] ghi chú 1A-{}: {}", so, chu);
	}

	private static String f(double v) {
		return String.format(Locale.ROOT, "%.2f", v);
	}

	// ---------- Dòng 28 ----------
	private static void khienPhan(Lan l) {
		l.be(7, 4);
		l.goi("bien_sau_cau_gai", Vec3.ZERO);
		String[] ten = {"chém một nhát", "không chém", "sói của người chơi cắn"};
		for (int k = 0; k < 3; k++) {
			int kieu = k;
			int[] so = {0, 0};
			Vec3[] cho = new Vec3[1];
			l.lam(() -> l.ghim(0, l.o(4, 0, 0)));
			l.cho(20); // đòn tay hồi đầy
			l.ra("Phồng Gai");
			l.doi("gương bật", 100, () -> l.t().baoDau > 0 && l.t().tDang > l.t().baoDau + 5);
			l.lam(() -> {
				Tran t = l.t();
				l.quenMat();
				so[0] = t.soDonPhan;
				if (kieu == 0) l.p(0).attack(t.boss);
				if (kieu == 2) {
					TamableAnimal soi = EntityTypes.WOLF.create(l.w, EntitySpawnReason.COMMAND);
					soi.tame(l.p(0));
					soi.setNoAi(true);
					soi.snapTo(t.boss.getX() + 1.5, t.boss.getY(), t.boss.getZ(), 0, 0);
					l.phu.add(soi);
					l.w.addFreshEntity(soi);
					soi.doHurtTarget(l.w, t.boss);
				}
			});
			l.doi("gương tan", 160, () -> l.t().dang == null || l.t().tDang > l.t().baoDau + 61);
			l.lam(() -> cho[0] = l.t().boss.position());
			l.doi("chiêu xong", 60, () -> l.t().dang == null);
			l.lam(() -> {
				Tran t = l.t();
				int khung = t.tDang - 1 - t.baoDau - 60, phan = t.soDonPhan - so[0];
				double mat = l.nguoi.getFirst().mat, dich = t.boss.position().distanceTo(cho[0]);
				String thay = "chủ mất " + f(mat) + " máu, " + phan + " đòn vào gương, boss khựng " + khung + " tick, dịch " + f(dich);
				boolean khongDanh = kieu == 1;
				l.kiem(ten[kieu], khongDanh ? mat == 0 && phan == 0 && khung == MdKhienPhan.KHUNG_TICK && dich < 0.8 : mat > 0 && phan > 0 && khung <= 0, thay);
			});
		}
	}

	// ---------- Dòng 29 ----------
	private static void hoVe(Lan l, String ma, boolean choHet) {
		if (LoaiBoss.theoMa(ma).kieu == LoaiBoss.Kieu.BOI) l.be(7, 4);
		l.goi(ma, Vec3.ZERO);
		l.toiGd(2);
		float[] mau = {0};
		int[] luc = {0};
		for (JsonObject c : Json2.ds(Kho2.mot("boss", ma), "chieu")) if ("he_khien".equals(Json2.chu(c, "modun", ""))) l.ra(Json2.chu(c, "ten", ""));
		l.doi("hộ vệ ra", 120, () -> l.t().khienLinh > 0);
		l.lam(() -> {
			Tran t = l.t();
			mau[0] = t.boss.getHealth();
			GayDon.don(l.p(0), t.boss, 30);
			l.kiem(ma + ": còn hộ vệ thì boss không mất máu", t.boss.getHealth() == mau[0], t.khienLinh + " hộ vệ, máu " + mau[0] + " -> " + t.boss.getHealth());
			boolean boi = t.loai.kieu == LoaiBoss.Kieu.BOI, toi = true;
			List<String> cho = new ArrayList<>();
			for (Tran.Linh x : t.linh.values()) {
				Vec3 v = x.m.position().subtract(l.tam);
				toi &= boi ? Ve.nuoc(l.w, x.m.position()) : Ve.ran(l.w, x.m.getX(), x.m.getY() - 0.3, x.m.getZ()) && Math.abs(v.y) < 3;
				toi &= !x.m.isInWall();
				cho.add(f(v.x) + " " + f(v.y) + " " + f(v.z));
			}
			l.kiem(ma + ": hộ vệ đứng chỗ tới được", toi, cho);
		});
		l.buoc(i -> {
			Tran t = l.t();
			luc[0] = i;
			if (t.khienLinh == 0 || i > 700) return true;
			if (!choHet && i % 5 == 0) for (Tran.Linh x : List.copyOf(t.linh.values())) GayDon.don(l.p(0), x.m, 200);
			return false;
		});
		l.lam(() -> {
			Tran t = l.t();
			yen(t);
			float truoc = t.boss.getHealth();
			GayDon.don(l.p(0), t.boss, 30);
			l.kiem(ma + (choHet ? ": hết giờ thì mất máu lại" : ": hạ hết hộ vệ thì mất máu lại"), t.khienLinh == 0 && t.boss.getHealth() < truoc,
				"sau " + luc[0] + " tick, máu " + truoc + " -> " + t.boss.getHealth());
		});
	}

	// ---------- Dòng 30 ----------
	private static void linhMuonVo(Lan l) {
		l.goi("nether_xam_trung", Vec3.ZERO);
		l.toiGd(2);
		int[] so = {0, 0};
		for (boolean co : new boolean[] {true, false}) {
			l.lam(() -> {
				l.ket.add(() -> CongTac.dat("nd.quai", false));
				CongTac.dat("nd.quai", co);
			});
			l.ra("Ấu Trùng Mượn Vỏ");
			l.doi("lính ra", 120, () -> l.t().dang == null && l.t().khienLinh > 0);
			l.lam(() -> {
				List<String> ds = new ArrayList<>();
				int dung = 0;
				for (Tran.Linh x : l.t().linh.values()) {
					String ma = Noi.quai.ma(x.m);
					if (!ma.isEmpty() == co) dung++;
					ds.add(ma.isEmpty() ? x.m.getType().toShortString() : ma);
				}
				l.kiem(co ? "bật nd.quai: lính mang thẻ dq2.quai" : "tắt nd.quai: ra lính hộ vệ thường", dung == ds.size() && dung > 0, ds);
				so[0] = l.doRoi();
			});
			if (co) {
				l.buoc(i -> {
					if (l.t().linh.isEmpty() || i > 200) return true;
					if (i % 5 == 0) for (Tran.Linh x : List.copyOf(l.t().linh.values())) GayDon.don(l.p(0), x.m, 500);
					return false;
				});
				l.cho(5);
				l.lam(() -> l.kiem("lính chết không rơi đồ, không rơi kinh nghiệm", l.t().linh.isEmpty() && l.doRoi() <= so[0], "còn " + l.t().linh.size() + " lính, rơi " + so[0] + " -> " + l.doRoi()));
			} else {
				l.buoc(i -> {
					so[1] = i;
					return l.t().khienLinh == 0 || i > 960;
				});
				l.lam(() -> l.kiem("không ai đánh lính thì boss miễn đòn không quá 45 giây", l.t().khienLinh == 0 && so[1] <= 900, f(so[1] / 20.0) + " giây"));
			}
		}
	}

	// ---------- Dòng 31 ----------
	private static void oNang(Lan l) {
		l.lam(() -> ghi("31", "trong mã, tham số nang từ 0,5 trở lên là ô nhẹ (hất lên), dưới 0,5 mới là ô nặng; thử bằng bien_sau_do_doc (nang 0)"));
		l.goi("bien_sau_do_doc", Vec3.ZERO);
		String[] ten = {"bước ra khỏi ô", "boss choáng", "boss chết"};
		for (int k = 0; k < 3; k++) {
			int kieu = k;
			l.lam(() -> l.ghim(0, l.o(8, 0, 0)));
			l.cho(3);
			l.ra("Boong Chồm");
			l.doi("ô mở", 120, () -> l.t().baoDau > 0 && l.t().tDang > l.t().baoDau + 3);
			l.lam(() -> {
				l.kiem("đứng trong ô thì không nhảy được", l.nhay() == 0 && l.conGhi(), "lực nhảy " + f(l.nhay()));
				Tran t = l.t();
				if (kieu == 0) l.ghim(0, l.o(17, 0, 0)); // hai ô kia ngả về giữa sân, đi ngược lại là ra ngoài cả ba
				else if (kieu == 1) t.choang(60, "thử");
				else t.boss.kill(l.w);
			});
			l.cho(4);
			l.lam(() -> l.kiem(ten[kieu] + " thì lực nhảy về 0,42 và hết ghì", Math.abs(l.nhay() - 0.42) < 0.001 && !l.conGhi(), "lực nhảy " + f(l.nhay())));
		}
		l.doi("báo kết quả", 60, () -> l.khi[0] > 0);
		l.lam(() -> l.kiem("hạ boss thì báo đã hạ đúng một lần", l.khi[0] == 1 && l.khi[1] == 1, l.khi[0] + " lần, hạ " + l.khi[1]));
	}

	// ---------- Dòng 32 ----------
	private static void satMoc(Lan l) {
		float[] mau = {0};
		l.goi("sa_mac_ba_dem_cat", Vec3.ZERO);
		khongUongThuoc(l);
		for (boolean sat : new boolean[] {false, true}) {
			l.lam(() -> mau[0] = l.datMau(sat));
			l.lam(() -> l.ghim(0, l.t().boss.position().add(2.5, 0, 0)));
			l.ra("Gắn Giờ");
			l.doi("bom nổ", 160, () -> l.t().ranh());
			l.lam(() -> l.xetMau("trả bom", mau[0], sat));
		}
		l.lam(() -> l.sangGdKe("trả bom"));
		l.dongTran();
		l.goi("bien_sau_luon_sam", Vec3.ZERO);
		l.lam(() -> mau[0] = l.datMau(true));
		kichMoi(l, DANH_TAY, new boolean[1]);
		l.lam(() -> l.xetMau("kích mồi", mau[0], true));
		l.lam(() -> l.sangGdKe("kích mồi"));
	}

	/**
	 * Thân phù thuỷ mất máu thì game cho 5 % mỗi tick lôi thuốc hồi máu ra uống. WitchMixin đặt require = 0 nên trượt thì im lặng:
	 * để boss mất máu 200 tick, tay không được cầm thuốc và máu không được tăng.
	 */
	private static void khongUongThuoc(Lan l) {
		float[] mau = {0, 0}; // vừa đặt, cao nhất trong lúc chờ
		boolean[] uong = {false};
		l.lam(() -> mau[0] = mau[1] = l.datMau(false));
		l.buoc(i -> {
			Mob boss = l.t().boss;
			uong[0] |= boss.getMainHandItem().is(Items.POTION) || boss instanceof Witch x && x.isDrinkingPotion();
			mau[1] = Math.max(mau[1], boss.getHealth());
			return i >= 200;
		});
		l.lam(() -> l.kiem(l.ma + ": thân phù thuỷ mất máu 200 tick, tay không cầm thuốc và máu không tăng",
			l.t().boss instanceof Witch && mau[0] < l.t().boss.getMaxHealth() && !uong[0] && mau[1] <= mau[0],
			(uong[0] ? "có cầm thuốc" : "tay không thuốc") + ", máu " + mau[0] + ", cao nhất " + mau[1] + ", thân " + l.t().boss.getType().toShortString()));
	}

	// ---------- Dòng 33 ----------
	private static void moiNo(Lan l) {
		l.lam(() -> ghi("33", "chuột phải gửi thẳng vào sự kiện bấm thực thể của game, vì người giả không gửi gói tin; tên là mũi tên thật có chủ, thả cách mồi 2,5 khối"));
		l.goi("bien_sau_luon_sam", Vec3.ZERO);
		for (int k = 0; k < 3; k++) {
			int cach = k;
			boolean[] da = {false};
			float[] mau = {0};
			l.lam(() -> mau[0] = l.datMau(false));
			kichMoi(l, cach, da);
			l.lam(() -> {
				double mat = (mau[0] - l.t().boss.getHealth()) / l.t().boss.getMaxHealth();
				l.kiem(CACH_CHAM.get(cach) + ": mồi bay về boss, trừ 1 %", da[0] && Math.abs(mat - MdMocNo.PHAN) < 0.002, "mồi " + (da[0] ? "đã bay" : "không bay") + ", boss mất " + f(mat * 100) + " %");
			});
		}
	}

	/** Ra "Cắm Cọc" rồi kích quả mồi theo một cách; da[0] thành true khi khung mồi biến mất trước lúc hết giờ. */
	private static void kichMoi(Lan l, int cach, boolean[] da) {
		Entity[] moi = {null};
		int[] luc = {0};
		l.lam(() -> l.ghim(0, l.o(8, 0, 0)));
		l.cho(20);
		l.ra("Cắm Cọc");
		l.buoc(i -> {
			List<Interaction> ds = l.khung();
			if (moi[0] == null) {
				if (ds.isEmpty()) return i > 40;
				moi[0] = ds.getFirst();
				l.canh(moi[0]);
				luc[0] = i;
				return false;
			}
			if (moi[0].isRemoved()) {
				da[0] = i - luc[0] < 60;
				return true;
			}
			int n = i - luc[0];
			if (n == 4 || cach == BAM_PHAI && (n == 8 || n == 12)) l.cham(cach, moi[0]);
			return i > 150;
		});
		l.doi("mồi tới boss", 160, () -> l.t().ranh());
	}

	// ---------- Dòng 34 ----------
	private static void hienLai(Lan l, String ma, String ten, boolean nguoiRoi) {
		l.goi(ma, Vec3.ZERO);
		l.ra(ten);
		l.doi("boss lặn mất", 60, () -> l.t().dangAn());
		l.lam(() -> {
			double co = l.co();
			if (nguoiRoi) {
				l.p(0).setGameMode(GameType.SPECTATOR); // người bị nhắm rời trận: Tran tự cắt chiêu
				l.p(0).setNoGravity(true); // người giả làm khán giả không tự lơ lửng: không giữ thì rơi xuyên đất xuống đáy thế giới mà chết
			}
			else l.t().cat(); // đúng hàm mà đổi giai đoạn gọi: lúc lặn boss không ăn đòn nên không đổi giai đoạn bằng đòn được
			ghi("34", ma + " lúc lặn cỡ " + f(co));
		});
		l.cho(4);
		l.lam(() -> l.kiem(ma + ": cắt chiêu lúc đang lặn thì hiện lại đúng cỡ", !l.t().dangAn() && l.dungCo() && l.t().dang == null && l.t().boss.isCustomNameVisible(), f(l.co()) + " / gốc " + f(l.t().loai.co)));
		l.nguoi(1);
		l.ra(ten);
		l.doi("chiêu chạy lại trọn vẹn", 400, () -> l.t().ranh());
		l.lam(() -> l.kiem(ma + ": lượt sau vẫn hiện lại đúng cỡ", !l.t().dangAn() && l.dungCo() && !khuonLoi(ma, ten), f(l.co())));
	}

	private static void chuSuoi(Lan l) {
		l.goi("sa_mac_chu_suoi", Vec3.ZERO);
		l.toiGd(3);
		double[] nho = {9};
		boolean[] guc = {false};
		Vec3[] suoi = {null};
		l.lam(() -> {
			l.ghim(0, l.o(12, 0, 0));
			l.t().dich(l.t().nha); // suối mọc cách boss 7 khối về phía người chơi, phải còn trong sân
		});
		l.cho(2);
		l.ra("Ấn Ngụm Cuối");
		l.cho(2);
		l.buoc(i -> {
			Tran t = l.t();
			if (suoi[0] == null) { // sáu viên đá xếp đều quanh suối
				List<Entity> da = l.vat(l.tam, 24, Display.BlockDisplay.class);
				if (da.isEmpty()) throw new IllegalStateException("không thấy đá quanh suối");
				double x = 0, z = 0;
				for (Entity e : da) {
					x += e.getX() / da.size();
					z += e.getZ() / da.size();
				}
				suoi[0] = new Vec3(x, l.tam.y, z);
			}
			int k = t.tDang - t.baoDau;
			l.ghim(0, vaoSuoi(k) ? suoi[0] : suoi[0].add(0, 0, 8));
			nho[0] = Math.min(nho[0], l.co());
			guc[0] |= t.dangChoang();
			return guc[0] || t.dang == null || i > 400;
		});
		l.doi("boss lớn lại", 200, () -> l.t().ranh());
		l.cho(5);
		l.lam(() -> l.kiem("sa_mac_chu_suoi: uống cạn suối thì gục, gục xong về cỡ gốc", guc[0] && l.dungCo() && nho[0] < l.t().loai.co * 0.8,
			(guc[0] ? "có gục" : "không gục") + ", nhỏ nhất " + f(nho[0]) + ", sau cùng " + f(l.co())));
	}

	/** Lịch uống của một người: phơi ngoài tới khi đỏ rực (80 trên 100) rồi vào uống ngụm lớn, ra phơi thêm một lát rồi vào uống nốt. */
	static boolean vaoSuoi(int k) {
		return k >= 80 && k < 97 || k >= 112;
	}

	// ---------- Dòng 41 ----------
	/** Boss thân thú phá: gói redstone-golem gọi golem vào sân nếu nó, hay lính cùng thân, thiếu thẻ SRG.Spawn. */
	private static void khongGolem(Lan l) {
		String ma = "bai_trieu_lau_thuyen";
		l.goi(ma, Vec3.ZERO);
		l.lam(() -> {
			Tran t = l.t();
			l.kiem(ma + ": thân thú phá mang thẻ SRG.Spawn ngay lúc vào sân", t.boss instanceof Ravager && t.boss.entityTags().contains("SRG.Spawn"),
				BuiltInRegistries.ENTITY_TYPE.getKey(t.boss.getType()) + " " + t.boss.entityTags());
			Mob linh = t.goi(EntityTypes.RAVAGER, "Thú phá thử", l.o(-6, 0, 0), 40, 1, 400, false, x -> x.setNoAi(true), null);
			l.kiem(ma + ": lính thân thú phá cũng mang thẻ ấy", linh != null && linh.entityTags().contains("SRG.Spawn"), linh == null ? "không gọi được" : linh.entityTags());
		});
		l.cho(100);
		l.lam(() -> {
			Vec3 c = l.t().boss.position();
			List<Entity> golem = l.w.getEntitiesOfClass(Entity.class, new AABB(c, c).inflate(48),
				e -> e.entityTags().contains("SRG.RedstoneGolem") || e.entityTags().contains("SRG.RedstoneMonstrosity"));
			l.kiem(ma + ": sau 100 tick không golem nào trong 48 khối", golem.isEmpty(), golem);
			golem.forEach(Entity::discard);
		});
	}

	// ---------- Dòng 35 ----------
	private static void kyTen(Lan l, String ma, String khuon, String ten) {
		if (LoaiBoss.theoMa(ma).kieu == LoaiBoss.Kieu.BOI) l.be(7, 4);
		l.goi(ma, Vec3.ZERO);
		l.lam(() -> l.gdCua = l.chieu(ten).gd());
		l.toiGd(0);
		for (int n = 1; n <= 2; n++) {
			int nguoi = n;
			int[] lau = {0};
			l.nguoi(n);
			l.ra(ten);
			l.lam(l::quenMat);
			l.buoc(i -> {
				lau[0] = i;
				return l.t().ranh() || i > 700;
			});
			l.buoc(i -> l.t().soVat() == 0 && l.t().linh.isEmpty() || i > 100);
			l.lam(() -> {
				Tran t = l.t();
				boolean loi = khuonLoi(khuon);
				l.kiem(ma + " «" + ten + "», " + nguoi + " người", t.ranh() && !loi && t.baoDau >= Mau.BAO_IT_NHAT && lau[0] > t.baoDau && t.soVat() == 0 && t.linh.isEmpty(),
					lau[0] + " tick, báo trước " + t.baoDau + ", " + t.soTrung + " đòn khi không né, mất " + f(l.nguoi.get(0).mat + l.nguoi.get(1).mat) + " máu, sót " + t.soVat() + " vật " + t.linh.size() + " lính" + (t.soVat() > 0 ? " " + vatSot(t) : "") + (loi ? ", KHUÔN NÉM LỖI" : ""));
			});
		}
	}

	/** Vật trận còn giữ, đếm theo kiểu: đúng hai sổ mà Tran.soVat() cộng lại. */
	private static String vatSot(Tran t) throws ReflectiveOperationException {
		Map<String, Integer> dem = new TreeMap<>();
		for (String ten : List.of("vat", "vet")) {
			Field so = Tran.class.getDeclaredField(ten);
			so.setAccessible(true);
			for (Object o : ((Map<?, ?>) so.get(t)).keySet()) {
				Entity e = (Entity) o;
				dem.merge((ten.equals("vat") ? "trang trí " : "báo đòn ") + e.getType().toShortString() + (e.isRemoved() ? " (đã gỡ)" : ""), 1, Integer::sum);
			}
		}
		return dem.toString();
	}

	/**
	 * Người tình cờ đứng ngoài dòng nước hay vệt nứt thì 0 đòn không nói lên gì. Ghim ngay vào khung đánh đầu tiên của chiêu (gốc một dòng nước,
	 * hay nút giữa một vệt mạch) suốt đợt cho tới khi trúng: chiêu phải đánh được người đứng đó.
	 */
	private static void dungTrongVung(Lan l, String ten, String vung) {
		l.lam(() -> l.t().dich(l.t().nha));
		l.ra(ten);
		l.doi("khung của «" + ten + "» dựng ra", 100, () -> !l.khung().isEmpty());
		l.lam(() -> l.ghim(0, l.khung().getFirst().position()));
		l.buoc(i -> l.t().soTrung > 0 || l.t().ranh() || i > 700);
		l.lam(() -> l.kiem(l.ma + " «" + ten + "»: đứng ngay trong " + vung + " thì trúng đòn", l.t().soTrung > 0, l.t().soTrung + " đòn"));
	}

	private static void vetTimMach(Lan l) {
		String ten = "Ấn Tim Mạch";
		l.goi("long_dat_to_mach", Vec3.ZERO);
		l.lam(() -> l.gdCua = l.chieu(ten).gd());
		l.toiGd(0);
		dungTrongVung(l, ten, "vệt mạch");
	}

	/** Một boss để nguyên lần đổi sân ở giai đoạn cuối: khép trận thì vật của luật sân thứ hai cũng phải được dọn. */
	private static void doiSanConDon(Lan l) {
		String ma = "rung_dam_ke_giu_dau_chan"; // luật thứ hai dựng đèn ngay nhịp đầu
		l.goi(ma, Vec3.ZERO);
		l.toiGd(LoaiBoss.theoMa(ma).soGd, true);
		l.doi("luật sân thứ hai dựng vật", 300, () -> DlTran.dem(l.t())[1] > 0 && l.t().soVat() > 0);
		l.lam(() -> l.kiem(ma + ": giai đoạn cuối đổi sang luật sân thứ hai, có vật để dọn", l.t().soVat() > 0, l.t().soVat() + " vật của sân"));
		l.dongTran(); // đòi 0 thực thể
	}

	private static boolean khuonLoi(String ma, String ten) throws ReflectiveOperationException {
		for (JsonObject c : Json2.ds(Kho2.mot("boss", ma), "chieu")) if (ten.equals(Json2.chu(c, "ten", ""))) return khuonLoi(Json2.chu(c, "modun", ""));
		return false;
	}

	/** Khuôn này đã từng ném lỗi giữa chiêu từ lúc mở server chưa: DlChieu nuốt lỗi để trận chạy tiếp, chỉ ghi vào sổ này. */
	private static boolean khuonLoi(String khuon) throws ReflectiveOperationException {
		Field so = DlChieu.class.getDeclaredField("DA_BAO");
		so.setAccessible(true);
		return ((Set<?>) so.get(null)).contains(khuon);
	}

	// ---------- Dòng 36 ----------
	/** Mỗi lượt chiêu thử lần lượt ba cách chạm vào bánh lái hay vây đá; vật xoay đi là nhát được tính. */
	private static void cachCham(Lan l, String ma, String ten, String khuon, int khoa) {
		boolean boi = LoaiBoss.theoMa(ma).kieu == LoaiBoss.Kieu.BOI;
		if (boi) l.be(7, 4);
		else l.vanh(13, 3);
		l.goi(ma, Vec3.ZERO);
		l.toiGd(3);
		int[] nhip = {0}, cach = {0}, cho = {0, 0}, chay = {0}, lau = {0}, nghi = {0};
		long[] dau = {0};
		Entity[] vat = {null};
		l.lam(() -> nhip[0] = (int) nhipCua(ma, ten, khuon));
		for (int k = 0; k < 4; k++) {
			l.lam(() -> {
				if (cach[0] >= 3 && chay[0] > 0) return;
				l.t().dich(l.t().nha); // vây và bánh lái mọc quanh chỗ boss đứng: về giữa sân để chúng không mọc ra ngoài bể
				l.raNgay(ten);
			});
			l.buoc(i -> {
				Tran t = l.t();
				if (t.dang == null && t.ranh()) {
					if (i > 0) {
						chay[0]++;
						lau[0] = Math.max(lau[0], i);
					}
					return true;
				}
				if (i > 700) return true;
				if (cho[0] > 0 && vat[0] != null) {
					if (t.dang == null || vat[0].isRemoved()) cho[0] = 0; // chiêu dọn vật thì hình đổi theo, không phải do nhát chạm
					else if (l.dau(vat[0]) != dau[0]) {
						cach[0]++;
						cho[0] = 0;
						nghi[0] = 16; // bánh lái quay thêm mười mấy tick, chờ nó đứng yên mới xét nhát sau
					} else cho[0]--;
					return false;
				}
				if (nghi[0] > 0) {
					nghi[0]--;
					return false;
				}
				int d = t.tDang - t.baoDau, m = d % nhip[0];
				if (cach[0] >= 3 || t.dang == null || t.baoDau < 0 || d < 0 || m < 1 || m > nhip[0] - khoa - 6) return false;
				List<Interaction> ds = l.khung();
				if (ds.isEmpty()) return false;
				vat[0] = ds.get(cho[1]++ % ds.size()); // vây đã nối đúng thì không xoay nữa, lần sau thử vây khác
				l.canh(vat[0]);
				dau[0] = l.dau(vat[0]);
				cho[0] = 7;
				l.cham(cach[0], vat[0]);
				return false;
			});
			l.lam(() -> cho[0] = 0);
		}
		l.lam(() -> {
			Tran t = l.t();
			for (int k = 0; k < 3; k++) l.kiem(ma + ": " + CACH_CHAM.get(k) + " vào " + (boi ? "vây đá" : "bánh lái") + " được tính", cach[0] > k, cach[0] > k ? "vật đã xoay" : "chưa xoay sau " + chay[0] + " lượt chiêu");
			l.kiem(ma + ": chiêu chạy hết ở giai đoạn 3, boss không kẹt", t.gd == 3 && chay[0] > 0 && !khuonLoi(khuon) && !t.boss.isInWall() && t.boss.position().distanceTo(t.nha) < t.banKinh(),
				chay[0] + " lượt, dài nhất " + lau[0] + " tick, boss cách nhà " + f(t.boss.position().distanceTo(t.nha)) + (t.boss.isInWall() ? ", đang trong khối" : ""));
		});
		if (khuon.equals("ky_bien_sau_ngan_dong")) dungTrongVung(l, ten, "dòng nước");
	}

	private static double nhipCua(String ma, String ten, String khuon) {
		for (JsonObject c : Json2.ds(Kho2.mot("boss", ma), "chieu")) if (ten.equals(Json2.chu(c, "ten", "")) && c.get("so") instanceof JsonObject so && so.has("nhip")) return so.get("nhip").getAsDouble();
		return Kho2.mot("modun", khuon).getAsJsonObject("so").getAsJsonObject("nhip").get("mac").getAsDouble();
	}

	// ---------- Dòng 37 ----------
	private static void soaiAn(Lan l) {
		l.goi("san_chuong_dai_soai", Vec3.ZERO);
		l.toiGd(2);
		for (int n = 1; n <= 2; n++) {
			int nguoi = n;
			l.nguoi(n);
			l.lam(() -> {
				l.ghim(0, l.o(14, 0, 0));
				l.ghim(1, nguoi == 1 ? l.o(0, 9, 14) : l.o(0, 0, 14));
			});
			l.ra("Soái Ấn");
			l.cho(2);
			l.lam(() -> l.kiem("số phó tướng với " + nguoi + " người", l.t().linh.size() == MdKySanChuongDaiSoai.soTuong(3, nguoi), l.t().linh.size()));
		}
		Vec3[] cho = {null, null};
		l.buoc(i -> {
			Mob deo = null;
			for (Tran.Linh x : l.t().linh.values()) if (x.m.getName().getString().contains("Mang Ấn")) deo = x.m;
			if (deo == null) return true;
			cho[0] = deo.position();
			GayDon.don(l.p(0), deo, 200);
			if (i > 60) throw new IllegalStateException("không hạ được phó tướng mang ấn");
			return false;
		});
		l.lam(() -> l.ghim(0, new Vec3(cho[0].x, l.tam.y, cho[0].z)));
		l.doi("người thứ nhất nhặt được ấn", 80, () -> l.giuAn(0));
		l.lam(() -> {
			Vec3 a = l.nguoi.get(0).ghim, h = Mau.huong(a, l.tam);
			cho[1] = a.add(h.scale(5));
			l.ghim(1, cho[1]);
			l.p(0).setYRot(Ve.yaw(h));
			l.ket.add(() -> l.p(0).setShiftKeyDown(false));
		});
		l.cho(3);
		l.lam(() -> {
			l.p(0).setYRot(Ve.yaw(cho[1].subtract(l.nguoi.get(0).ghim)));
			l.p(0).setShiftKeyDown(true);
		});
		int[] lau = {-1};
		l.buoc(i -> {
			if (l.giuAn(1)) lau[0] = i;
			return lau[0] >= 0 || i > 40;
		});
		l.lam(() -> {
			l.p(0).setShiftKeyDown(false);
			l.ghim(1, cho[1].add(0, 0, 3));
		});
		l.cho(3);
		l.lam(() -> l.kiem("hai người thì ấn chuyền được, đi theo người bắt", lau[0] >= 0 && l.giuAn(1), lau[0] >= 0 ? "bắt được sau " + lau[0] + " tick" : "không bắt được"));
	}

	// ---------- Dòng 38 ----------
	private static void dan(Lan l, String ma, String ten, int gd) {
		l.goi(ma, Vec3.ZERO);
		l.toiGd(gd);
		Vec3 dung = l.o(13, 0, 0);
		l.lam(() -> {
			l.ghim(0, dung);
			for (int z = -1; z <= 1; z++) for (int y = 0; y < 4; y++) l.dat(l.giua.offset(11, y, z), Blocks.STONE);
		});
		l.cho(2);
		l.lam(() -> l.t().dich(l.t().nha));
		l.ra(ten);
		int[] bay = {0};
		l.doi("đạn tan", 260, () -> {
			if (l.t().dang == null && l.t().soVat() > 0) bay[0]++;
			return l.t().ranh();
		});
		l.lam(() -> {
			l.kiem(ma + " «" + ten + "»: đứng sau cột đặc thì đạn tan", bay[0] >= 5 && l.t().soTrung == 0 && l.t().soVat() == 0,
				"đạn bay " + bay[0] + " tick, " + l.t().soTrung + " đòn trúng, còn " + l.t().soVat() + " vật");
			for (int z = -1; z <= 1; z++) for (int y = 0; y < 4; y++) l.dat(l.giua.offset(11, y, z), Blocks.AIR);
		});
		int[] so = {0, 0}; // lượt trúng, lượt có đạn tới gần để mà né
		for (int k = 0; k < 10; k++) {
			int luot = k;
			boolean[] toi = {false};
			Vec3[] di = {null};
			Map<UUID, Vec3> truoc = new HashMap<>();
			l.lam(() -> {
				l.ghim(0, dung);
				l.t().dich(l.t().nha);
			});
			l.cho(2);
			l.ra(ten);
			l.buoc(i -> {
				Tran t = l.t();
				if (t.ranh() || i > 260) return true;
				if (t.dang != null) return false; // đạn còn treo quanh boss
				Vec3 p = l.nguoi.getFirst().ghim, ngay = null;
				double gan = 9;
				for (Entity e : l.vat(p, 9, Display.BlockDisplay.class)) {
					Vec3 cu = truoc.put(e.getUUID(), e.position());
					double xa = e.position().distanceTo(p.add(0, 1, 0));
					if (cu == null || xa >= gan) continue;
					gan = xa;
					ngay = e.position().subtract(cu);
				}
				if (gan > 4) di[0] = null;
				if (di[0] == null && gan <= 3 && ngay != null) di[0] = buocNgang(ngay, luot % 2 == 0);
				if (di[0] == null) return false;
				toi[0] = true;
				l.ghim(0, p.add(di[0]));
				return false;
			});
			l.lam(() -> {
				if (l.t().soTrung > 0) so[0]++;
				if (toi[0]) so[1]++;
			});
		}
		l.lam(() -> {
			l.kiem(ma + " «" + ten + "»: bước ngang lúc đạn cách 3 khối, đủ mười lượt có đạn tới", so[1] == 10, "trúng " + so[0] + "/10, đạn tới gần " + so[1] + "/10");
			if (so[0] >= 10) ghi("38", ma + " «" + ten + "» trúng cả 10 lượt" + (gd == 1 ? ": đề nghị hạ toc xuống 0,4" : ", bước ngang không né nổi"));
		});
		// cách né nữa là bỏ chạy: chạy nước rút theo vòng quanh giữa sân từ lúc đạn rời tay; chỉ ghi số
		int[] chay = {0, 0}; // lượt trúng, lượt có đạn bay
		for (int k = 0; k < 10; k++) {
			boolean phai = k % 2 == 0;
			boolean[] tha = {false};
			l.lam(() -> {
				l.ghim(0, dung);
				l.t().dich(l.t().nha);
			});
			l.cho(2);
			l.ra(ten);
			l.buoc(i -> {
				Tran t = l.t();
				if (t.ranh() || i > 260) return true;
				if (t.dang != null) return false; // đạn còn treo quanh boss
				tha[0] |= t.soVat() > 0;
				l.ghim(0, chayVong(l.tam, l.nguoi.getFirst().ghim, phai));
				return false;
			});
			l.lam(() -> {
				if (l.t().soTrung > 0) chay[0]++;
				if (tha[0]) chay[1]++;
			});
		}
		l.lam(() -> ghi("38", ma + " «" + ten + "», chạy nước rút " + CHAY_NUOC_RUT + " khối mỗi tick theo vòng quanh giữa sân: trúng " + chay[0] + "/10, có đạn bay " + chay[1] + "/10"));
	}

	/** Một tick chạy nước rút theo vòng tròn quanh giua, giữ nguyên khoảng cách tới giua. */
	static Vec3 chayVong(Vec3 giua, Vec3 p, boolean phai) {
		Vec3 r = p.subtract(giua);
		double goc = Math.toDegrees(CHAY_NUOC_RUT / Math.hypot(r.x, r.z));
		return giua.add(Mau.xoayNgang(r, phai ? goc : -goc));
	}

	/** Một tick đi bộ vuông góc với hướng đạn bay. */
	static Vec3 buocNgang(Vec3 bay, boolean phai) {
		Vec3 h = new Vec3(bay.x, 0, bay.z);
		if (h.lengthSqr() < 1e-8) h = new Vec3(1, 0, 0);
		return Mau.xoayNgang(h.normalize(), phai ? 90 : -90).scale(BUOC_DI);
	}

	// ---------- Dòng 39 ----------
	private static void doiO(Lan l) {
		l.goi("phe_tich_cuu_quan", new Vec3(-15, 0, 0));
		double canh = 3;
		int[] dot = {-1}, sau = {0};
		Vec3[] luoi = {null};
		l.lam(() -> l.ghim(0, l.o(15, 0, 0)));
		l.cho(12);
		l.ra("Đóng Triện");
		l.buoc(i -> {
			Tran t = l.t();
			if (i > 260) return true;
			int moi = t.baoDau + 8, qua = t.tDang - 1, thu = qua / moi, k = qua % moi;
			if (t.dang != null && k == 2 && thu != dot[0]) {
				dot[0] = thu;
				Vec3 p = l.nguoi.getFirst().ghim;
				luoi[0] = p;
				List<Vec3> xanh = new ArrayList<>();
				// tấm phẳng gắn ở mép bắc của ô, dài canh - 0,4 về phía nam
				for (Entity e : l.vat(p, 14, Display.TextDisplay.class)) xanh.add(new Vec3(e.getX(), l.tam.y, e.getZ() + (canh - 0.4) / 2));
				if (thu == 0) {
					boolean quanh = !xanh.isEmpty();
					for (Vec3 g : xanh) quanh &= Math.abs(g.x - p.x) <= 2 * canh + 0.1 && Math.abs(g.z - p.z) <= 2 * canh + 0.1;
					l.kiem("lưới dựng quanh người chơi, cách nhà của boss 30 khối", quanh && p.distanceTo(t.nha) > 29, xanh.size() + " ô xanh, cách nhà " + f(p.distanceTo(t.nha)));
				}
				if (xanh.isEmpty()) throw new IllegalStateException("không thấy ô xanh");
				Vec3 toi = thu == 1 ? oDo(p, xanh, canh) : xanh.stream().min(Comparator.comparingDouble(g -> g.distanceToSqr(l.tam))).get(); // về phía giữa sân, kẻo ba đợt đi dần ra mép
				l.ghim(0, toi);
				l.quenMat();
				return false;
			}
			boolean het = t.dang == null && ++sau[0] >= 4;
			if (dot[0] >= 0 && (k == t.baoDau + 3 || het) && luoi[0] != null) {
				double mat = l.nguoi.getFirst().mat;
				boolean xanh = dot[0] != 1;
				l.kiem("đợt " + (dot[0] + 1) + (xanh ? ": đứng ô xanh không mất máu" : ": đứng ô đỏ mất máu"), xanh ? mat == 0 : mat > 0, "mất " + f(mat));
				if (!xanh) {
					double cho = l.mauMotDon("Đóng Triện");
					l.kiem("ô đỏ mất đúng số của chiêu, không cộng cấp Runeforged", Math.abs(mat - cho) < 0.01, "mất " + f(mat) + ", chờ " + f(cho));
				}
				luoi[0] = null;
			}
			return het;
		});
		l.lam(() -> l.kiem("đủ ba đợt", dot[0] == 2, dot[0] + 1));
	}

	/** Tâm một ô không xanh gần tâm lưới nhất; xanh là tâm các ô xanh. */
	static Vec3 oDo(Vec3 tam, List<Vec3> xanh, double canh) {
		Vec3 chon = null;
		for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
			Vec3 c = tam.add(x * canh, 0, z * canh);
			if (xanh.stream().anyMatch(g -> Math.abs(g.x - c.x) < 1 && Math.abs(g.z - c.z) < 1)) continue;
			if (chon == null || c.distanceToSqr(tam) < chon.distanceToSqr(tam)) chon = c;
		}
		if (chon == null) throw new IllegalStateException("cả lưới đều xanh");
		return chon;
	}

	/** Đòn của quái lên người chơi theo độ khó, đúng phép tính của game. */
	static double theoDoKho(Difficulty kho, double st) {
		return switch (kho) {
			case PEACEFUL -> 0;
			case EASY -> Math.min(st / 2 + 1, st);
			case NORMAL -> st;
			case HARD -> st * 1.5;
		};
	}

	// ---------- Dòng 40 ----------
	private static void sanChat(Lan l, String ma, int kieu) {
		Vec3 nha = List.of(new Vec3(0, 6, 0), new Vec3(-5, 0, 0), new Vec3(22, 0, 0), new Vec3(-3, 0, 0), Vec3.ZERO).get(kieu);
		Vec3 dung = List.of(new Vec3(1, 6, 1), new Vec3(5, 0, 0), new Vec3(25, 0, 0), new Vec3(4, 0, 0), new Vec3(2, 0, 0)).get(kieu);
		if (kieu == 4) l.be(3, 4);
		else l.lam(() -> {
			if (kieu == 0) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y < 6; y++) l.dat(l.giua.offset(x, y, z), Blocks.STONE);
			if (kieu == 1) l.phong(12, 2, 5);
			if (kieu == 3) l.phong(6, 6, 3);
		});
		l.lam(() -> l.ghim(0, l.tam.add(dung)));
		l.goi(ma, nha);
		boolean[] dau = {false};
		int[] so = {0, 0, 0, 0}; // số tick lọt vực, số tick liền trong khối, nhiều nhất, số tick thấp hơn hẳn chỗ gọi
		List<String> hut = new ArrayList<>(), da = new ArrayList<>();
		l.lam(() -> dau[0] = l.t().boss.isInWall());
		// hai chiêu mẫu; cả hai đều không tìm được chỗ thì lấy tiếp từng chiêu di chuyển cho tới khi có một chiêu chạy được
		List<String[]> chieu = chonChieu(Json2.ds(Kho2.mot("boss", ma), "chieu"), Integer.MAX_VALUE);
		int[] duoc = {0}; // số chiêu đã tìm được chỗ
		for (int k = 0; k < chieu.size(); k++) {
			String[] c = chieu.get(k);
			boolean mauDau = k < 2;
			if (!mauDau && !CAN_CHO.contains(c[1])) continue;
			boolean[] thu = {false};
			l.lam(() -> {
				thu[0] = mauDau || duoc[0] == 0;
				if (thu[0]) l.t().dich(l.t().nha);
			});
			l.cho(2);
			l.buoc(i -> !thu[0] || l.t().ranh() || i > 60);
			l.lam(() -> {
				if (thu[0]) l.raNgay(c[0]);
			});
			l.buoc(i -> {
				if (!thu[0]) return true;
				Tran t = l.t();
				if (t.boss == null) return true;
				if (t.boss.getY() < l.tam.y - 2) so[0]++;
				if (t.boss.getY() < t.nha.y - 2) so[3]++;
				so[1] = t.boss.isInWall() ? so[1] + 1 : 0;
				so[2] = Math.max(so[2], so[1]);
				return t.ranh() || i > 130;
			});
			l.lam(() -> {
				if (!thu[0]) return;
				Tran t = l.t();
				da.add(c[1]);
				if (t.dang == null && t.tDang < Mau.BAO_IT_NHAT) hut.add(c[1]);
				else duoc[0]++;
				if (khuonLoi(c[1])) hut.add(c[1] + " ném lỗi");
				yen(t);
			});
		}
		l.cho(20);
		l.lam(() -> {
			Tran t = l.t();
			boolean ket = t.boss != null && t.boss.isInWall();
			boolean sach = so[0] == 0 && (dau[0] || !ket && so[2] <= 60) && hut.stream().noneMatch(x -> x.contains("lỗi"));
			String y = SAN_CHAT.get(kieu) + ", " + ma + " (" + t.loai.kieu + ")";
			String thay = "chiêu " + da + ", lọt vực " + so[0] + " tick, " + (kieu == 0 ? "ở dưới chân trụ " + so[3] + " tick, " : "") + "trong khối lâu nhất " + so[2] + " tick" + (dau[0] ? " (lúc gọi ra đã chạm khối vì thân to hơn chỗ)" : "") + (hut.isEmpty() ? "" : ", không tìm được chỗ: " + hut);
			if (sach && duoc[0] == 0) Khoi2.LOG.info("[Thu] BO QUA 40: {}: không chiêu di chuyển nào tìm được chỗ nên không đo được gì ({})", y, thay);
			else l.kiem(y, sach, thay);
		});
	}

	/** n chiêu {tên, khuôn} để ép ở sân chật: khuôn cần tìm chỗ đi trước, chiêu ghép và ký tên bỏ qua. */
	static List<String[]> chonChieu(List<JsonObject> ds, int n) {
		List<String[]> ra = new ArrayList<>();
		for (boolean can : new boolean[] {true, false}) for (JsonObject c : ds) {
			String m = Json2.chu(c, "modun", "");
			if (ra.size() < n && !m.isEmpty() && !m.startsWith("ky_") && CAN_CHO.contains(m) == can) ra.add(new String[] {Json2.chu(c, "ten", ""), m});
		}
		return ra;
	}

	// ---------- Khung ----------
	/** Cắt chiêu, bỏ choáng và bất tử để ép được chiêu kế ngay. */
	private static void yen(Tran t) {
		t.cat();
		t.choang = 0;
		t.xoaChoang();
		t.batTu = 0;
	}

	private interface Buoc {
		/** i: tick thứ mấy của bước; true = xong bước. */
		boolean chay(int i) throws Exception;
	}

	private static final class Nguoi {
		final String ten;
		/** Chỗ bị giữ đứng yên; null là để tự do, chỉ kéo về khi văng khỏi sân. */
		@Nullable Vec3 ghim;
		/** Máu đã mất từ lần quên gần nhất. */
		double mat;

		Nguoi(String ten) {
			this.ten = ten;
		}
	}

	/** Một làn: một sân, hai người giả, mỗi lúc một dòng việc. */
	private static final class Lan {
		final BaiThu2.Bai b;
		final ServerLevel w;
		final BlockPos giua;
		final Vec3 tam;
		final Deque<Dong> hang;
		final List<Nguoi> nguoi;
		final Deque<Buoc> buoc = new ArrayDeque<>();
		/** Khối của sân và khối thêm riêng cho dòng đang làm, kèm khối cũ để trả. */
		final Map<BlockPos, BlockState> san = new LinkedHashMap<>(), them = new LinkedHashMap<>();
		final List<Entity> phu = new ArrayList<>();
		/** Chunk do bài này ghim, để lúc dọn chỉ thả đúng những chunk ấy. */
		final List<int[]> daEp = new ArrayList<>();
		/** Việc phải làm khi dòng này khép lại, kể cả khi hỏng. */
		final List<BaiThu2.Viec> ket = new ArrayList<>();
		String so = "";
		boolean dangKet;
		int dem, gdCua;
		String ma = "";
		@Nullable Tran tran;
		@Nullable UUID raid;
		/** Số lần trận báo kết quả, và trong đó bao nhiêu lần là hạ được. */
		int[] khi = {0, 0};

		Lan(BaiThu2.Bai b, ServerLevel w, BlockPos giua, Deque<Dong> hang, String... ten) {
			this.b = b;
			this.w = w;
			this.giua = giua;
			this.hang = hang;
			tam = Vec3.atBottomCenterOf(giua);
			nguoi = List.of(new Nguoi(ten[0]), new Nguoi(ten[1]));
		}

		// Nhịp
		/** true: hết việc. */
		boolean nhip() {
			try {
				giuNguoi();
			} catch (RuntimeException | LinkageError e) {
				hong(e);
			}
			if (buoc.isEmpty()) {
				if (!so.isEmpty() && !dangKet) {
					dangKet = true;
					khep();
				} else {
					try {
						boTran(); // lượt khép trước có thể đã hỏng: đừng để boss, bể nước, công tắc của dòng cũ sang dòng mới
					} catch (RuntimeException | LinkageError e) {
						hong(e);
					}
					Dong d = hang.poll();
					dangKet = false;
					so = d == null ? "" : d.so;
					if (d == null) return true;
					try {
						vaoSan();
						d.soan.accept(this);
					} catch (RuntimeException | LinkageError e) {
						hong(e);
					}
				}
			}
			Buoc x = buoc.peek();
			if (x == null) return false;
			try {
				if (!x.chay(dem++)) return false;
				if (buoc.peek() == x) buoc.poll();
			} catch (Exception | LinkageError e) {
				hong(e);
			}
			dem = 0;
			return false;
		}

		private void boTran() {
			xaKet();
			UUID u = raid;
			raid = null;
			tran = null;
			if (u != null) Noi.boss.tan(u);
			donDong();
		}

		private void hong(Throwable e) {
			Khoi2.LOG.error("[Thu] 1A-{} {} ném lỗi", so, ma, e);
			kiem(ma + " ném lỗi giữa bài", false, e);
			buoc.clear();
			dem = 0;
		}

		void buoc(Buoc x) {
			buoc.add(x);
		}

		void lam(BaiThu2.Viec v) {
			buoc.add(i -> {
				v.chay();
				return true;
			});
		}

		void cho(int n) {
			buoc.add(i -> i >= n);
		}

		/** Quá hạn thì bỏ phần còn lại của dòng này. */
		void doi(String y, int han, BooleanSupplier dung) {
			buoc.add(i -> {
				if (dung.getAsBoolean()) return true;
				if (i < han) return false;
				kiem(ma + " chờ " + y, false, "quá " + han + " tick");
				buoc.clear();
				return true;
			});
		}

		void kiem(String y, boolean dung, Object thay) {
			b.kiem("1A-" + so + " " + y, dung, thay);
		}

		// Người
		ServerPlayer p(int k) {
			ServerPlayer p = b.nguoi(nguoi.get(k).ten);
			if (p == null) throw new IllegalStateException("người giả " + nguoi.get(k).ten + " không còn trong server");
			return p;
		}

		void ghim(int k, Vec3 cho) {
			nguoi.get(k).ghim = cho;
			p(k).setPos(cho);
		}

		void quenMat() {
			nguoi.forEach(n -> n.mat = 0);
		}

		private void giuNguoi() {
			for (Nguoi n : nguoi) {
				ServerPlayer p = b.nguoi(n.ten);
				if (p == null || so.isEmpty()) continue;
				if (Guc.dangGuc(p)) Guc.ep(p, false);
				if (!p.isSpectator() && p.isAlive()) {
					float mat = p.getMaxHealth() - p.getHealth();
					if (mat > 0.001f) n.mat += mat;
					p.setHealth(p.getMaxHealth());
					p.getFoodData().setFoodLevel(20);
				}
				p.resetFallDistance();
				if (n.ghim != null) {
					if (p.position().distanceToSqr(n.ghim) > 0.0025) p.setPos(n.ghim);
					p.setDeltaMovement(Vec3.ZERO);
				} else if (p.level() != w || p.getY() < tam.y - 1 || Math.hypot(p.getX() - tam.x, p.getZ() - tam.z) > NUA - 6) p.teleportTo(w, tam.x + 6, tam.y, tam.z, Set.of(), 90, 0, true);
			}
		}

		/** Đầu mỗi dòng: người giả có mặt, sinh tồn, máu dày, đứng trong sân. */
		private void vaoSan() {
			for (int k = 0; k < 2; k++) {
				int ai = k;
				String ten = nguoi.get(k).ten;
				nguoi.get(k).ghim = null;
				lam(() -> {
					if (b.nguoi(ten) == null) b.lenh("player " + ten + " spawn");
				});
				doi("người giả " + ten + " vào", 200, () -> b.nguoi(ten) != null);
				lam(() -> {
					ServerPlayer p = p(ai);
					p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(MAU_NGUOI);
					p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(SUC_NGUOI);
					p.setHealth(p.getMaxHealth());
					p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, -1, 0, false, false));
					p.teleportTo(w, tam.x + 6, tam.y, tam.z + 2 * ai, Set.of(), 90, 0, true);
				});
			}
			nguoi(1);
		}

		/** Chỉ n người đầu ở trong trận, người kia thành khán giả. */
		void nguoi(int n) {
			lam(() -> {
				for (int k = 0; k < 2; k++) {
					GameType kieu = k < n ? GameType.SURVIVAL : GameType.SPECTATOR;
					if (p(k).gameMode.getGameModeForPlayer() != kieu) p(k).setGameMode(kieu);
					p(k).setNoGravity(kieu == GameType.SPECTATOR); // người giả làm khán giả không tự lơ lửng, không giữ thì rơi xuống đáy thế giới
				}
			});
			buoc(i -> tran == null || tran.xong || tran.gan.size() == n || i > 40);
		}

		// Trận
		Tran t() {
			if (tran == null) throw new IllegalStateException("chưa có trận");
			if (tran.xong && khi[1] == 0) throw new IllegalStateException("trận " + ma + " dừng giữa chừng");
			return tran;
		}

		/** Gọi boss bằng cửa chung với một mã trận riêng (không trao quà), gỡ luật sân và cách phá để chỉ còn chiêu cần đo. */
		void goi(String maBoss, Vec3 lech) {
			lam(() -> {
				ma = maBoss;
				tran = null;
			});
			buoc(i -> {
				UUID u = UUID.randomUUID();
				int[] dau = {0, 0};
				Vec3 nha = tam.add(lech);
				if (!Noi.boss.goi(maBoss, w, nha, 1, 1, u, (ha, cong) -> {
					dau[0]++;
					if (ha) dau[1]++;
				})) {
					if (i < 100) return false;
					throw new IllegalStateException("không gọi được " + maBoss);
				}
				raid = u;
				khi = dau;
				for (Tran x : SoTran.dang.values()) if (x.w == w && x.nha.equals(nha) && x.loai.ma.equals(maBoss)) tran = x;
				if (tran == null) throw new IllegalStateException("gọi được " + maBoss + " mà không thấy trận trong sổ");
				tran.thu = true;
				tran.khongChem = true;
				tran.batTu = 0;
				return true;
			});
			doi("boss thấy người", 80, () -> !t().gan.isEmpty() && DlTran.dem(t())[0] >= 0);
			lam(() -> goLuat(t()));
		}

		private static void goLuat(Tran t) throws ReflectiveOperationException {
			Field f = DlTran.class.getDeclaredField("SO");
			f.setAccessible(true);
			Object so = ((Map<?, ?>) f.get(null)).get(t);
			for (String ten : List.of("pha", "san")) {
				Field x = so.getClass().getDeclaredField(ten);
				x.setAccessible(true);
				((DlTran.Day<?>) x.get(so)).donHet();
			}
			if (DlTran.dem(t)[0] + DlTran.dem(t)[1] != 0) throw new IllegalStateException("không gỡ hết luật sân");
		}

		/** Đánh cho boss qua mốc máu tới giai đoạn gd như trong trận thật; 0 là tới gdCua. Sân đổi ở giai đoạn cuối thì gỡ luôn. */
		void toiGd(int gd) {
			toiGd(gd, false);
		}

		/** doiSan: để nguyên lần đổi sân mà trận đã hẹn. */
		void toiGd(int gd, boolean doiSan) {
			buoc(i -> {
				Tran t = t();
				yen(t);
				if (t.gd >= (gd > 0 ? gd : gdCua)) return true;
				if (i > 60) throw new IllegalStateException("không sang được giai đoạn " + (t.gd + 1));
				t.boss.setHealth(t.boss.getMaxHealth() * t.loai.nguong(t.gd) + 1);
				GayDon.don(p(0), t.boss, t.boss.getMaxHealth() * 0.08);
				return false;
			});
			// boss hạng S vừa sang giai đoạn cuối: DlSanDoi hẹn 60 tick nữa dựng luật sân thứ hai, vật của luật ấy sẽ lẫn vào số vật của chiêu
			if (!doiSan) lam(() -> {
				Field hen = DlSanDoi.class.getDeclaredField("HAN");
				hen.setAccessible(true);
				((Map<?, ?>) hen.get(null)).remove(t());
				goLuat(t());
			});
			cho(12); // đổi giai đoạn hất người ra và hiện vòng hạt
		}

		Chieu chieu(String ten) {
			for (Chieu c : t().loai.chieu) if (c.ten().equals(ten)) return c;
			throw new IllegalStateException(ma + " không có chiêu " + ten);
		}

		void ra(String ten) {
			buoc(i -> t().ranh() || i > 60);
			lam(() -> raNgay(ten));
		}

		void raNgay(String ten) {
			Tran t = t();
			Chieu c = chieu(ten);
			yen(t);
			t.raChieu(c);
			if (t.dang == null || t.chieuDang != c) throw new IllegalStateException("không ép được chiêu " + ten);
		}

		/** Khép trận đang mở: báo kết quả đúng một lần, không sót vật, lính, khối. */
		void dongTran() {
			lam(() -> {
				if (raid != null) Noi.boss.tan(raid);
			});
			cho(4);
			lam(() -> {
				if (raid == null) return;
				raid = null;
				tran = null;
				int vat = sot();
				List<String> khoi = khoiSot();
				kiem(ma + ": khép trận sạch", khi[0] == 1 && vat == 0 && khoi.isEmpty(),
					"báo kết quả " + khi[0] + " lần, sót " + vat + " thực thể, " + khoi.size() + " khối" + (khoi.isEmpty() ? "" : " " + khoi.subList(0, Math.min(6, khoi.size()))));
			});
		}

		private void khep() {
			lam(this::xaKet);
			dongTran();
			lam(this::donDong);
		}

		private void xaKet() {
			for (BaiThu2.Viec v : List.copyOf(ket)) {
				try {
					v.chay();
				} catch (Exception e) {
					Khoi2.LOG.error("[Thu] 1A-{} trả lại không được", so, e);
				}
			}
			ket.clear();
		}

		private void donDong() {
			phu.forEach(Entity::discard);
			phu.clear();
			tra(them);
			for (Entity e : w.getEntitiesOfClass(Entity.class, vung(), DlThu2C::doRoiRa)) e.discard();
			ma = "";
		}

		// Đo
		AABB vung() {
			return new AABB(giua).inflate(NUA + 8, 24, NUA + 8);
		}

		/** Vật, lính, boss còn sót. Xác đang ngã thì game tự gỡ sau 20 tick, không tính. */
		private int sot() {
			return w.getEntitiesOfClass(Entity.class, vung(), e -> !e.isRemoved() && !(e instanceof LivingEntity x && x.isDeadOrDying()) && (e.entityTags().contains(DqBoss.VAT) || e.entityTags().contains(DqBoss.LINH) || e.entityTags().contains(DqBoss.THE))).size();
		}

		/** Khối lạ trên sân: không phải kính nền, không phải khối bài tự đặt. Khối mod khác tự đặt (KHOI_MOD_KHAC) thì gỡ và ghi chú. */
		private List<String> khoiSot() {
			List<String> ds = new ArrayList<>();
			for (int x = -NUA; x <= NUA; x++) for (int z = -NUA; z <= NUA; z++) for (int y = -1; y < 6; y++) {
				BlockPos o = giua.offset(x, y, z);
				if (them.containsKey(o)) continue;
				BlockState k = w.getBlockState(o);
				if (y < 0 ? k.is(Blocks.GLASS) : k.isAir()) continue;
				String ten = BuiltInRegistries.BLOCK.getKey(k.getBlock()).toString(), cho = " ở " + x + " " + y + " " + z;
				if (KHOI_MOD_KHAC.contains(ten)) {
					w.setBlock(o, (y < 0 ? Blocks.GLASS : Blocks.AIR).defaultBlockState(), 2 | 16);
					ghi(so, "gỡ " + ten + " của mod khác" + cho);
				} else ds.add(ten + cho);
			}
			return ds;
		}

		int doRoi() {
			return w.getEntitiesOfClass(Entity.class, vung(), DlThu2C::doRoiRa).size();
		}

		/** Vật trưng bày của trận quanh c, không tính đồ đeo trên thân boss. */
		List<Entity> vat(Vec3 c, double r, Class<? extends Entity> kieu) {
			return List.copyOf(w.getEntitiesOfClass(kieu, new AABB(c, c).inflate(r), e -> !e.isPassenger() && e.entityTags().contains(DqBoss.VAT)));
		}

		/** Khung nhận đòn (mồi, bánh lái, vây) đang có trên sân. */
		List<Interaction> khung() {
			return w.getEntitiesOfClass(Interaction.class, new AABB(tam, tam).inflate(16), e -> e.entityTags().contains(DqBoss.VAT));
		}

		/** Dấu của các vật trưng bày gắn ở phần trên của khung e: xoay hay dời một chút là đổi. */
		long dau(Entity e) {
			long ra = 0;
			for (Entity x : vat(e.position(), 3, Display.class)) {
				if (Math.hypot(x.getX() - e.getX(), x.getZ() - e.getZ()) > 1.6 || x.getY() < e.getY() + 0.6) continue;
				ra += Math.round(x.getX() * 100) * 31 + Math.round(x.getY() * 100) * 17 + Math.round(x.getZ() * 100) * 7 + x.getUUID().hashCode() % 1000;
			}
			return ra;
		}

		/** Phía trống để bắn vào e: không vướng khối, xa boss nhất. */
		private Vec3 huongBan(Entity e) {
			Vec3 chon = new Vec3(0, 0, 1);
			double xa = -1;
			for (int k = 0; k < 8; k++) {
				Vec3 h = Mau.xoayNgang(new Vec3(1, 0, 0), 45 * k), a = e.position().add(h.scale(2.5)).add(0, 0.6, 0);
				double boss = a.distanceTo(t().boss.position());
				if (boss <= xa || w.clip(new ClipContext(a, e.position().add(0, 0.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p(0))).getType() != HitResult.Type.MISS) continue;
				xa = boss;
				chon = h;
			}
			return chon;
		}

		/** Cho người thứ nhất đứng cạnh e, không chắn đường tên. */
		void canh(Entity e) {
			ghim(0, e.position().add(Mau.xoayNgang(huongBan(e), 90).scale(1.6)));
		}

		void cham(int cach, Entity e) {
			ServerPlayer p = p(0);
			if (cach == DANH_TAY) p.attack(e);
			else if (cach == BAM_PHAI) UseEntityCallback.EVENT.invoker().interact(p, w, InteractionHand.MAIN_HAND, e, null);
			else {
				Vec3 h = huongBan(e);
				Arrow m = new Arrow(w, p, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
				m.setPos(e.position().add(h.scale(2.5)).add(0, 0.6, 0));
				m.shoot(-h.x, 0, -h.z, 2, 0);
				phu.add(m);
				w.addFreshEntity(m);
			}
		}

		double nhay() {
			return p(0).getAttributeValue(Attributes.JUMP_STRENGTH);
		}

		boolean conGhi() {
			return p(0).getAttribute(Attributes.JUMP_STRENGTH).hasModifier(MdTrongLuc.KHONG_NHAY.id()) || p(0).getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(MdTrongLuc.CHAM_CHAN.id());
		}

		double co() {
			return t().boss.getAttributeValue(Attributes.SCALE);
		}

		boolean dungCo() {
			return Math.abs(co() - t().loai.co) < 0.01;
		}

		/** Đưa máu boss về giữa giai đoạn, hoặc sát ngay trên mốc; trả số máu vừa đặt. */
		float datMau(boolean sat) {
			Tran t = t();
			yen(t);
			float toiDa = t.boss.getMaxHealth();
			t.boss.setHealth(toiDa * (sat ? t.loai.nguong(t.gd) : 0.9f) + (sat ? 2 : 0));
			return t.boss.getHealth();
		}

		/**
		 * Máu người chơi thứ nhất mất vì một đòn trọn của chiêu ten, người trần: số khai trong dữ liệu, các hệ số của trận và máy chủ,
		 * độ khó của game, phần bớt khi đánh một mình. Không có hệ số cấp quái nào.
		 */
		double mauMotDon(String ten) {
			Tran t = t();
			for (JsonObject c : Json2.ds(Kho2.mot("boss", ma), "chieu")) if (ten.equals(Json2.chu(c, "ten", ""))) {
				double st = Json2.so(c, "st", 0) * t.heSt * CauHinh.heSoSatThuong * CauHinh.cua(t.loai).satThuong();
				return theoDoKho(w.getDifficulty(), st) * t.suc.he(p(0));
			}
			throw new IllegalStateException(ma + " không có chiêu " + ten);
		}

		void xetMau(String viec, float truoc, boolean sat) {
			Tran t = t();
			float toiDa = t.boss.getMaxHealth(), sau = t.boss.getHealth(), moc = toiDa * t.loai.nguong(t.gd);
			String thay = "máu " + truoc + " -> " + sau + ", mốc " + moc + ", tối đa " + toiDa;
			if (sat) kiem(viec + " sát mốc: máu không tụt dưới mốc", t.gd == 1 && sau < truoc && sau >= moc, thay);
			else kiem(viec + " trừ 1 %", Math.abs((truoc - sau) / toiDa - 0.01) < 0.002, thay);
		}

		void sangGdKe(String viec) {
			Tran t = t();
			yen(t);
			float truoc = t.boss.getHealth();
			GayDon.don(p(0), t.boss, t.boss.getMaxHealth() * 0.05);
			kiem("sau " + viec + ", đòn kế tiếp chuyển giai đoạn, máu không nhảy lên", t.gd == 2 && t.boss.getHealth() <= truoc, "giai đoạn " + t.gd + ", máu " + truoc + " -> " + t.boss.getHealth());
		}

		/** Soái ấn đang lơ lửng trên đầu người thứ k. */
		boolean giuAn(int k) {
			Vec3 p = p(k).position();
			for (Entity e : vat(p.add(0, 2, 0), 2, Display.ItemDisplay.class)) if (Math.hypot(e.getX() - p.x, e.getZ() - p.z) < 0.4 && e.getY() - p.y > 2) return true;
			return false;
		}

		// Sân
		Vec3 o(double x, double y, double z) {
			return tam.add(x, y, z);
		}

		private static final int CHUNK = (NUA >> 4) + 2;

		void ep(int x, int z) {
			int cx = (giua.getX() >> 4) + x, cz = (giua.getZ() >> 4) + z;
			if (w.setChunkForced(cx, cz, true)) daEp.add(new int[] {cx, cz});
		}

		boolean daNap() {
			for (int x = -CHUNK; x <= CHUNK; x++) for (int z = -CHUNK; z <= CHUNK; z++) {
				if (!Ve.nap(w, giua.getX() + 16 * x, giua.getZ() + 16 * z)) return false;
			}
			return w.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(giua.getX() >> 4, giua.getZ() >> 4).pack());
		}

		/** Một cột của sân: nền kính (quái không tự sinh trên kính), phía trên để trống. */
		void lat(int x) {
			for (int z = -NUA; z <= NUA; z++) {
				dat(san, giua.offset(x, -1, z), Blocks.GLASS.defaultBlockState());
				for (int y = 0; y < CAO; y++) if (!w.getBlockState(giua.offset(x, y, z)).isAir()) dat(san, giua.offset(x, y, z), Blocks.AIR.defaultBlockState());
			}
		}

		void dat(BlockPos o, Block k) {
			dat(them, o, k.defaultBlockState());
		}

		private void dat(Map<BlockPos, BlockState> so, BlockPos o, BlockState moi) {
			so.putIfAbsent(o, w.getBlockState(o));
			w.setBlock(o, moi, 2 | 16);
		}

		private void tra(Map<BlockPos, BlockState> so) {
			so.forEach((o, cu) -> w.setBlock(o, cu, 2 | 16));
			so.clear();
		}

		/** Bể nước tròn thành kính trên mặt sân, và cho người thứ nhất xuống bể. */
		void be(int r, int sau) {
			lam(() -> {
				for (int y = 0; y < sau; y++) for (int x = -r - 2; x <= r + 2; x++) for (int z = -r - 2; z <= r + 2; z++) {
					double xa = Math.hypot(x, z);
					if (xa > r && xa <= r + 1.5) dat(giua.offset(x, y, z), Blocks.GLASS);
				}
				for (int y = 0; y < sau; y++) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (Math.hypot(x, z) <= r) dat(giua.offset(x, y, z), Blocks.WATER);
				ghim(0, o(r - 1.5, 0, 0));
				ghim(1, o(0, 0, r - 1.5));
			});
		}

		void vanh(int r, int cao) {
			lam(() -> {
				for (int y = 0; y < cao; y++) for (int x = -r - 2; x <= r + 2; x++) for (int z = -r - 2; z <= r + 2; z++) {
					double xa = Math.hypot(x, z);
					if (xa > r && xa <= r + 1.5) dat(giua.offset(x, y, z), Blocks.STONE);
				}
			});
		}

		/** Phòng đá kín, trong lòng dài 2 dx + 1, rộng 2 dz + 1, cao cao khối. */
		void phong(int dx, int dz, int cao) {
			for (int x = -dx - 1; x <= dx + 1; x++) for (int z = -dz - 1; z <= dz + 1; z++) for (int y = 0; y <= cao; y++) {
				if (Math.abs(x) > dx || Math.abs(z) > dz || y == cao) dat(giua.offset(x, y, z), Blocks.STONE);
			}
		}

		// Dọn
		/** Chạy cả khi bài hỏng giữa chừng: mỗi phần tự chịu lỗi của mình để phần sau vẫn được dọn. */
		void donHet() {
			buoc.clear();
			xaKet();
			List<BaiThu2.Viec> viec = new ArrayList<>();
			viec.add(() -> {
				if (raid != null) Noi.boss.tan(raid);
			});
			viec.add(this::donDong);
			viec.add(() -> tra(san));
			viec.add(() -> {
				for (int[] c : daEp) w.setChunkForced(c[0], c[1], false);
				daEp.clear();
			});
			for (Nguoi n : nguoi) viec.add(() -> traNguoi(b.nguoi(n.ten)));
			for (BaiThu2.Viec v : viec) {
				try {
					v.chay();
				} catch (Exception | LinkageError e) {
					Khoi2.LOG.error("[Thu] dọn sân boss-3 không xong", e);
				}
			}
			raid = null;
			tran = null;
		}

		/** Trả chỉ số gốc và xoá hồ sơ mà việc hạ boss đã ghi cho người giả. */
		private static void traNguoi(@Nullable ServerPlayer p) throws ReflectiveOperationException {
			if (p == null) return;
			p.setShiftKeyDown(false);
			p.removeAllEffects();
			p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1);
			p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
			p.setHealth(p.getMaxHealth());
			p.setGameMode(GameType.SURVIVAL);
			p.setNoGravity(false);
			p.getInventory().clearContent();
			SoTran.quen(p.getUUID());
			ThoiQuen.xoa(p.getUUID());
			Field loai = HoSo.class.getDeclaredField("LOAI");
			loai.setAccessible(true);
			((AttachmentTarget) p).removeAttached((AttachmentType<?>) loai.get(null));
		}
	}

	private static boolean doRoiRa(Entity e) {
		return e instanceof ItemEntity || e instanceof ExperienceOrb;
	}
}
