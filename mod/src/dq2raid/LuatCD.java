package dq2raid;

import com.google.gson.JsonObject;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Tám luật chiến dịch của raid mới, thuần tính toán: nhận cảnh trong sân (vị trí người, quái, cửa), trả lời đợt này thắng, hỏng hay còn đánh.
 * Không đụng lớp nào của game; ChienDich dựng cảnh, vẽ hình và làm những việc luật nhờ (goi, loi, dich). Số của từng luật ở dq2/raid/cd_*.json.
 */
abstract sealed class LuatCD {
	/** Một chỗ trong sân. */
	record Cho(double x, double y, double z) {
		/** Khoảng cách trên mặt phẳng. */
		double xa(Cho k) {
			return Math.hypot(x - k.x, z - k.z);
		}

		/** Trong vòng r trên mặt phẳng và không lệch tầng. */
		boolean gan(Cho k, double r) {
			return xa(k) <= r && Math.abs(y - k.y) <= 5;
		}

		Cho toi(Cho k, double t) {
			return new Cho(x + (k.x - x) * t, y + (k.y - y) * t, z + (k.z - z) * t);
		}
	}

	record Nguoi(UUID id, Cho o, boolean cui) {}

	record Quai(UUID id, Cho o) {}

	/** Cảnh một nhịp: người đứng được (không gục), quái của trận còn sống. */
	record Canh(List<Nguoi> nguoi, List<Quai> quai, Cho tam, List<Cho> cua) {
		boolean coQuai(UUID id) {
			for (Quai q : quai) if (q.id.equals(id)) return true;
			return false;
		}

		@Nullable Nguoi nguoi(UUID id) {
			for (Nguoi p : nguoi) if (p.id.equals(id)) return p;
			return null;
		}
	}

	enum Kq { DANG, THANG, HONG }

	/** Lời báo một lần, kèm tiếng chuông; ChienDich đọc rồi xoá. */
	final List<String> loi = new ArrayList<>();
	/** Xin thả thêm quái, mỗi số là một cửa (-1: cửa nào cũng được); ChienDich đọc rồi xoá. */
	final List<Integer> goi = new ArrayList<>();
	/** Số người lúc mở đợt, từ 1. */
	int soNguoi = 1;
	/** Giây đã qua của đợt. */
	double gio;
	/** Thứ tự đợt trong trận, từ 1. */
	int dot;
	private final JsonObject so;

	private LuatCD(JsonObject so) {
		this.so = so;
	}

	/** null khi không có luật cho mã này. */
	static @Nullable LuatCD tao(String ma, JsonObject so, Random boc) {
		return switch (ma) {
			case "cd_giu_thanh" -> new GiuThanh(so);
			case "cd_ho_tong" -> new HoTong(so);
			case "cd_san_tuong" -> new SanTuong(so, boc);
			case "cd_thu_tro" -> new ThuTro(so);
			case "cd_dem_dai" -> new DemDai(so);
			case "cd_hai_cua" -> new HaiCua(so);
			case "cd_im_lang" -> new ImLang(so);
			case "cd_lien_tram" -> new LienTram(so);
			default -> null;
		};
	}

	final double so(String k, double macDinh) {
		return Json2.so(so, k, macDinh);
	}

	final void mo(Canh c, int nguoi, int dot) {
		soNguoi = Math.max(1, nguoi);
		this.dot = dot;
		gio = 0;
		loi.clear();
		goi.clear();
		moDot(c);
	}

	final Kq nhip(Canh c, double giay) {
		gio += giay;
		return tinh(c, giay);
	}

	abstract void moDot(Canh c);

	abstract Kq tinh(Canh c, double giay);

	/** Khung hỏi khi hết quái: DANG là đợt chưa xong. */
	Kq hetQuai(Canh c) {
		return Kq.THANG;
	}

	/** Quái mới vào đợt; trả cửa nó phải đứng (-1: để nguyên). */
	int sinh(UUID id) {
		return -1;
	}

	void ha(UUID id, Cho o) {}

	/** Con cu vừa hoá thành con moi, vẫn là một con quái ấy. */
	void doiXac(UUID cu, UUID moi) {}

	/** Việc phải làm, báo lúc mở đợt. */
	abstract String viec();

	/** Dòng tình hình đang chạy. */
	abstract String dong();

	/** Vì sao đợt hỏng, không có dấu chấm ở cuối. */
	String viSao() {
		return "Không kịp việc của đợt";
	}

	/** Chỗ quái không bận người thì kéo tới; null là để chúng tự do. */
	@Nullable Cho dich() {
		return null;
	}

	// ---------- phép tính dùng chung ----------
	/** goc cho một người, mỗi người thêm cộng them; tính tới 8 người. */
	static double theoNguoi(double goc, double them, int n) {
		return goc + them * (Math.clamp(n, 1, 8) - 1);
	}

	static String dongHo(double giay) {
		int g = (int) Math.ceil(Math.max(0, giay));
		return g / 60 + ":" + (g % 60 < 10 ? "0" : "") + g % 60;
	}

	static String thanh(double phan) {
		int n = (int) Math.round(Math.clamp(phan, 0, 1) * 10);
		return "█".repeat(n) + "░".repeat(10 - n);
	}

	/** Hai cửa xa nhau nhất; dưới hai cửa thì null. */
	static int @Nullable [] haiCua(List<Cho> cua) {
		int[] ra = null;
		double xa = -1;
		for (int i = 0; i < cua.size(); i++) for (int j = i + 1; j < cua.size(); j++) if (cua.get(i).xa(cua.get(j)) > xa) {
			xa = cua.get(i).xa(cua.get(j));
			ra = new int[] {i, j};
		}
		return ra;
	}

	/** Người gần nhất trong vòng r mà hop cho phép. */
	private static @Nullable Nguoi ganNhat(Canh c, Cho o, double r, java.util.function.Predicate<Nguoi> hop) {
		Nguoi ra = null;
		for (Nguoi p : c.nguoi) if (p.o.gan(o, r) && hop.test(p) && (ra == null || p.o.xa(o) < ra.o.xa(o))) ra = p;
		return ra;
	}

	// ---------- giữ thành ----------
	/** Quái kéo tới gặm lõi ở tâm sân. Lõi còn khi hết giờ thì bầy rút, khỏi cần hạ hết. */
	static final class GiuThanh extends LuatCD {
		double mau, day;
		Cho o = new Cho(0, 0, 0);
		int canh;
		private int baoToi;

		GiuThanh(JsonObject so) {
			super(so);
		}

		@Override
		void moDot(Canh c) {
			o = c.tam;
			day = theoNguoi(so("mau", 120), so("mau_them", 40), soNguoi);
			mau = mau <= 0 ? day : Math.min(day, mau + day * so("hoi", 0.35));
			baoToi = 0;
		}

		@Override
		Kq tinh(Canh c, double giay) {
			canh = 0;
			for (Quai q : c.quai) if (q.o.gan(o, so("tam_gam", 3.5))) canh++;
			// quanh lõi chỉ đủ chỗ cho chừng ấy con cùng gặm; không chặn thì cả bầy ập tới là lõi vỡ trước khi kịp chạy về
			if (canh > 0) mau -= Math.min(canh, theoNguoi(so("gam_tran", 5), so("gam_tran_them", 2), soNguoi)) * so("gam", 1.2) * giay;
			else if (ganNhat(c, o, so("tam_va", 3), p -> true) != null) mau = Math.min(day, mau + so("va", 1.5) * giay);
			if (mau <= 0) {
				mau = 0;
				return Kq.HONG;
			}
			int moc = mau < day * 0.25 ? 2 : mau < day * 0.5 ? 1 : 0;
			if (moc > baoToi) loi.add(moc == 2 ? "Lõi sắp vỡ! Về đánh bật lũ quanh lõi ngay." : "Lõi mất nửa máu, cần người về giữ.");
			baoToi = Math.max(moc, baoToi);
			return gio >= so("giay", 100) ? Kq.THANG : Kq.DANG;
		}

		@Override
		String viSao() {
			return "Lõi đã vỡ";
		}

		@Override
		Cho dich() {
			return o;
		}

		@Override
		String viec() {
			return "Quái nhắm vào lõi giữa sân. Giữ lõi " + dongHo(so("giay", 100)) + " là bầy rút.";
		}

		@Override
		String dong() {
			return "Lõi " + thanh(mau / day) + (canh > 0 ? " bị " + canh + " con gặm" : "") + " · còn " + dongHo(so("giay", 100) - gio);
		}
	}

	// ---------- hộ tống ----------
	/** Xe đi từ cửa này sang cửa đối diện, chỉ lăn khi có người đi kèm và không bị quái chắn. Xe tới nơi là xong đợt. */
	static final class HoTong extends LuatCD {
		Cho tu = new Cho(0, 0, 0), den = tu;
		double tienDo;
		/** 0 đang lăn, 1 không ai đi kèm, 2 bị chắn. */
		int ket;

		HoTong(JsonObject so) {
			super(so);
		}

		@Override
		void moDot(Canh c) {
			int[] h = haiCua(c.cua);
			Cho a = h == null ? new Cho(c.tam.x - 14, c.tam.y, c.tam.z) : c.cua.get(h[0]).toi(c.tam, 0.1);
			Cho b = h == null ? new Cho(c.tam.x + 14, c.tam.y, c.tam.z) : c.cua.get(h[1]).toi(c.tam, 0.1);
			tu = dot % 2 == 1 ? a : b;
			den = dot % 2 == 1 ? b : a;
			tienDo = 0;
			ket = 1;
		}

		Cho xe() {
			return tu.toi(den, tienDo);
		}

		@Override
		Kq tinh(Canh c, double giay) {
			Cho x = xe();
			int kem = 0;
			boolean chan = false;
			for (Nguoi p : c.nguoi) if (p.o.gan(x, so("tam_kem", 5))) kem++;
			for (Quai q : c.quai) chan |= q.o.gan(x, so("tam_chan", 3));
			ket = chan ? 2 : kem == 0 ? 1 : 0;
			double truoc = tienDo;
			if (ket == 0) tienDo += giay / so("giay_di", 70) * Math.min(1.6, theoNguoi(1, so("them", 0.2), kem)) * (c.quai.isEmpty() ? 2 : 1);
			if (truoc < 0.5 && tienDo >= 0.5) loi.add("Xe qua nửa đường. Dọn sẵn lối phía trước.");
			if (tienDo >= 1) {
				tienDo = 1;
				return Kq.THANG;
			}
			return gio >= so("han", 240) ? Kq.HONG : Kq.DANG;
		}

		@Override
		Kq hetQuai(Canh c) {
			return tienDo >= 1 ? Kq.THANG : Kq.DANG;
		}

		@Override
		String viSao() {
			return "Hết giờ mà xe chưa tới nơi";
		}

		@Override
		Cho dich() {
			return xe();
		}

		@Override
		String viec() {
			return "Đi sát xe thì xe mới lăn, quái đứng chắn thì xe dừng. Đưa xe tới cửa bên kia trong " + dongHo(so("han", 240)) + ".";
		}

		@Override
		String dong() {
			return "Xe " + thanh(tienDo) + (ket == 2 ? " bị chắn đường" : ket == 1 ? " đang chờ người đi kèm" : " đang lăn") + " · còn " + dongHo(so("han", 240) - gio);
		}
	}

	// ---------- săn tướng ----------
	/** Ba con trong bầy là tướng ẩn, lộ dấu hiệu theo nhịp. Hạ đủ là bầy tan; hạ nhầm lính thì tướng hồi máu. */
	static final class SanTuong extends LuatCD {
		static final List<String> DAU_HIEU = List.of("khói trắng bốc trên đầu", "lửa xanh dưới chân", "nốt nhạc bay quanh thân", "tia điện loé trên mình");
		final Set<UUID> tuong = new HashSet<>();
		/** Tướng vừa chọn, ChienDich tăng máu rồi xoá. */
		final List<UUID> moi = new ArrayList<>();
		/** Số lần tướng được hồi máu vì lính ngã; ChienDich đọc rồi xoá. */
		int hoi;
		int daHa;
		/** Nhịp này tướng lộ dấu. */
		boolean lo;
		private double loLuc;
		private final Random boc;

		SanTuong(JsonObject so, Random boc) {
			super(so);
			this.boc = boc;
		}

		int dauHieu() {
			return Math.floorMod(dot - 1, DAU_HIEU.size());
		}

		private int can() {
			return (int) so("tuong", 3);
		}

		/** Máu của tướng nhân lên bao nhiêu. */
		double heMau() {
			return theoNguoi(so("mau", 1.8), so("mau_them", 0.3), soNguoi);
		}

		@Override
		void moDot(Canh c) {
			tuong.clear();
			moi.clear();
			hoi = daHa = 0;
			loLuc = 0;
			lo = false;
		}

		@Override
		Kq tinh(Canh c, double giay) {
			for (UUID u : List.copyOf(tuong)) if (!c.coQuai(u)) {
				tuong.remove(u);
				daHa++;
				loi.add(daHa < can() ? "Hạ được một tướng ẩn, còn " + (can() - daHa) + "." : "Đủ " + can() + " tướng, bầy vỡ trận!");
			}
			if (daHa >= can()) return Kq.THANG;
			// chờ bầy vào sân rồi mới chọn, để tướng lẫn trong đám chứ không phải ba con đầu tiên
			if (gio >= so("cho", 5)) {
				List<Quai> linh = new ArrayList<>(c.quai);
				linh.removeIf(q -> tuong.contains(q.id));
				while (daHa + tuong.size() < can() && !linh.isEmpty()) {
					UUID u = linh.remove(boc.nextInt(linh.size())).id;
					tuong.add(u);
					moi.add(u);
				}
			}
			lo = !tuong.isEmpty() && gio >= loLuc;
			if (lo) loLuc = gio + so("nhip_lo", 4);
			return Kq.DANG;
		}

		@Override
		void ha(UUID id, Cho o) {
			if (!tuong.contains(id) && !tuong.isEmpty()) hoi++;
		}

		@Override
		void doiXac(UUID cu, UUID moi) {
			if (tuong.remove(cu)) tuong.add(moi);
		}

		@Override
		String viec() {
			return "Ba tướng trốn trong bầy, dấu nhận ra: " + DAU_HIEU.get(dauHieu()) + ". Hạ nhầm lính thì tướng hồi máu.";
		}

		@Override
		String dong() {
			return "Tướng ẩn đã hạ " + daHa + "/" + can() + " · tìm con có " + DAU_HIEU.get(dauHieu());
		}
	}

	// ---------- thu tro ----------
	/** Quái ngã để lại tro; nhặt đem về bệ giữa sân. Đủ tro là bầy tan. Gục hay rời sân thì tro trên người rơi lại. */
	static final class ThuTro extends LuatCD {
		static final int TRAN = 40;

		static final class Dam {
			final Cho o;
			int so;
			double con;

			Dam(Cho o, int so, double con) {
				this.o = o;
				this.so = so;
				this.con = con;
			}
		}

		final List<Dam> dat = new ArrayList<>();
		final Map<UUID, Integer> mang = new HashMap<>();
		private final Map<UUID, Cho> choCuoi = new HashMap<>();
		Cho be = new Cho(0, 0, 0);
		int nop, can;
		private int roi;
		/** Số giây sân đã sạch quái: hết hạn chờ thì xét luôn, để một người mang tro đứng yên không giữ cả đội lại. */
		private double vang;

		ThuTro(JsonObject so) {
			super(so);
		}

		@Override
		void moDot(Canh c) {
			dat.clear();
			mang.clear();
			choCuoi.clear();
			be = c.tam;
			nop = roi = 0;
			vang = 0;
			can = (int) Math.round(theoNguoi(so("can", 8), so("can_them", 3), soNguoi));
		}

		@Override
		void ha(UUID id, Cho o) {
			roi++;
			tha(o, 1);
		}

		private void tha(Cho o, int n) {
			if (dat.size() < TRAN) dat.add(new Dam(o, n, so("chay", 30)));
			else dat.getLast().so += n;
		}

		/** Đợt ít quái hơn số tro cần thì chỉ đòi bằng số tro đã rơi. */
		int canThat(boolean hetQuai) {
			return hetQuai ? Math.min(can, roi) : can;
		}

		@Override
		Kq tinh(Canh c, double giay) {
			vang = c.quai.isEmpty() ? vang + giay : 0;
			for (UUID u : List.copyOf(mang.keySet())) {
				if (c.nguoi(u) != null) continue;
				tha(choCuoi.getOrDefault(u, be), mang.remove(u));
				loi.add("Người mang tro vừa ngã, tro rơi lại tại chỗ!");
			}
			int tran = (int) so("mang", 4);
			for (Dam d : dat) {
				d.con -= giay;
				Nguoi p = ganNhat(c, d.o, so("tam_nhat", 1.8), x -> mang.getOrDefault(x.id, 0) < tran);
				if (p == null) continue;
				int lay = Math.min(d.so, tran - mang.getOrDefault(p.id, 0));
				mang.merge(p.id, lay, Integer::sum);
				d.so -= lay;
			}
			dat.removeIf(d -> d.so <= 0 || d.con <= 0);
			for (Nguoi p : c.nguoi) {
				choCuoi.put(p.id, p.o);
				if (p.o.gan(be, so("tam_be", 3)) && mang.containsKey(p.id)) nop += mang.remove(p.id);
			}
			return nop >= can ? Kq.THANG : Kq.DANG;
		}

		@Override
		Kq hetQuai(Canh c) {
			int dich = canThat(true);
			if (nop >= dich) return Kq.THANG;
			if ((!dat.isEmpty() || !mang.isEmpty()) && vang < so("doi", 40)) return Kq.DANG;
			return nop * 2 >= dich ? Kq.THANG : Kq.HONG;
		}

		@Override
		String viSao() {
			return "Quá nửa số tro không về tới bệ";
		}

		@Override
		String viec() {
			return "Nhặt tro quái đánh rơi, mỗi người mang tối đa " + (int) so("mang", 4) + ", đem về bệ giữa sân. Đủ " + can + " là bầy tan.";
		}

		@Override
		String dong() {
			int cam = 0, dangRoi = 0;
			for (int n : mang.values()) cam += n;
			for (Dam d : dat) dangRoi += d.so;
			return "Tro trên bệ " + nop + "/" + canThat(vang > 0) + " · đang mang " + cam + " · trên đất " + dangRoi + (vang > 0 ? " · còn " + dongHo(so("doi", 40) - vang) : "");
		}
	}

	// ---------- đêm dài ----------
	/** Chỉ quanh đuốc là an toàn. Một người cầm lâu thì bỏng tay, phải đặt xuống hoặc chuyền; đuốc nằm đất thì lụi dần. Sống tới sáng là xong. */
	static final class DemDai extends LuatCD {
		static final class Duoc {
			Cho o;
			@Nullable UUID ai;
			double giu, sang, bo;

			Duoc(Cho o, double sang) {
				this.o = o;
				this.sang = sang;
			}
		}

		final List<Duoc> duoc = new ArrayList<>();
		/** Người đang ở ngoài sáng quá lâu. */
		final Set<UUID> toi = new HashSet<>();
		private final Map<UUID, Double> nghiTay = new HashMap<>(), ngoai = new HashMap<>();
		private double sangRoi;
		private boolean vang;

		DemDai(JsonObject so) {
			super(so);
		}

		static int soDuoc(int nguoi) {
			return 1 + (Math.max(1, nguoi) - 1) / 2;
		}

		@Override
		void moDot(Canh c) {
			duoc.clear();
			toi.clear();
			nghiTay.clear();
			ngoai.clear();
			sangRoi = 0;
			int n = soDuoc(soNguoi);
			for (int i = 0; i < n; i++) {
				double g = Math.PI * 2 * i / n, r = n == 1 ? 0 : 5;
				duoc.add(new Duoc(new Cho(c.tam.x + Math.cos(g) * r, c.tam.y, c.tam.z + Math.sin(g) * r), so("sang", 7)));
			}
		}

		@Override
		Kq tinh(Canh c, double giay) {
			vang = c.quai.isEmpty();
			sangRoi += giay * (vang ? so("nhanh", 3) : 1);
			nghiTay.replaceAll((u, v) -> v - giay);
			nghiTay.values().removeIf(v -> v <= 0);
			double to = so("sang", 7), nho = so("sang_it", 3.5);
			for (Duoc d : duoc) {
				Nguoi p = d.ai == null ? null : c.nguoi(d.ai);
				if (p != null) {
					d.o = p.o;
					d.giu += giay;
					d.sang = Math.min(to, d.sang + giay * 1.5);
					boolean bong = d.giu >= so("tay", 20);
					if (bong || p.cui && d.giu >= 1) {
						if (bong) loi.add(soNguoi > 1 ? "Đuốc nóng quá phải bỏ xuống, người khác nhặt lên đi!" : "Đuốc nóng quá phải bỏ xuống, đứng sát đợi nguội tay rồi nhặt lại.");
						nghiTay.put(p.id, bong ? so("nghi", 5) : 2);
						d.ai = null;
						d.bo = 0;
					}
					continue;
				}
				d.ai = null; // người cầm đã ngã hoặc rời sân: đuốc nằm lại chỗ cuối
				d.bo += giay;
				d.sang = Math.max(nho, d.sang - giay * (to - nho) / so("lui", 15));
				if (Math.abs(d.o.y - c.tam.y) > 8 || d.bo > so("ve_tam", 25)) {
					d.o = c.tam;
					d.bo = 0;
				}
				Nguoi nhat = ganNhat(c, d.o, so("tam_nhat", 1.8), x -> !nghiTay.containsKey(x.id) && duoc.stream().noneMatch(k -> x.id.equals(k.ai)));
				if (nhat != null) {
					d.ai = nhat.id;
					d.giu = 0;
				}
			}
			toi.clear();
			for (Nguoi p : c.nguoi) {
				double t = trongSang(p.o) ? 0 : ngoai.getOrDefault(p.id, 0.0) + giay;
				ngoai.put(p.id, t);
				if (t > so("chiu", 2) && gio > so("dau", 10)) toi.add(p.id);
			}
			return sangRoi >= so("giay", 90) ? Kq.THANG : Kq.DANG;
		}

		boolean trongSang(Cho o) {
			for (Duoc d : duoc) if (o.gan(d.o, d.sang)) return true;
			return false;
		}

		@Override
		Kq hetQuai(Canh c) {
			return sangRoi >= so("giay", 90) ? Kq.THANG : Kq.DANG;
		}

		@Override
		String viec() {
			return "Ở trong vòng sáng của đuốc, ra ngoài là mất máu. Cầm lâu bỏng tay: cúi người (Shift) để đặt xuống cho bạn nhặt.";
		}

		@Override
		String dong() {
			double tay = -1;
			for (Duoc d : duoc) if (d.ai != null) tay = Math.max(tay, so("tay", 20) - d.giu);
			return "Trời sáng sau " + dongHo((so("giay", 90) - sangRoi) / (vang ? so("nhanh", 3) : 1)) + (tay < 0 ? " · đuốc nằm đất, đang lụi" : " · còn cầm được " + (int) Math.ceil(tay) + " giây");
		}
	}

	// ---------- hai cửa ----------
	/** Hai bầy ở hai cửa đối nhau. Dọn sạch một bên thì bên kia phải hết trong ít giây, không thì cửa đã dọn lại nhả quái. */
	static final class HaiCua extends LuatCD {
		static final List<String> TEN = List.of("đỏ", "xanh");
		final Map<UUID, Integer> phia = new HashMap<>();
		/** Hai bầy vừa hết gần cùng lúc; ChienDich thưởng máu rồi xoá. */
		boolean khop;
		private final int[] cua = {0, 1}, tong = new int[2], song = new int[2];
		private double trongLuc, sinhLuc;
		private int lech;
		private boolean dangCo;

		HaiCua(JsonObject so) {
			super(so);
		}

		/** Càng đông thì cửa sổ càng hẹp. */
		double cuaSo() {
			return Math.max(so("giay_it", 10), theoNguoi(so("giay", 20), -so("giay_bot", 2), soNguoi));
		}

		@Override
		void moDot(Canh c) {
			phia.clear();
			khop = false;
			tong[0] = tong[1] = song[0] = song[1] = lech = 0;
			trongLuc = -1;
			sinhLuc = 0;
			dangCo = false;
			int[] h = haiCua(c.cua);
			cua[0] = h == null ? -1 : h[0];
			cua[1] = h == null ? -1 : h[1];
		}

		@Override
		int sinh(UUID id) {
			int p = song[0] <= song[1] ? 0 : 1;
			phia.put(id, p);
			song[p]++;
			tong[p]++;
			sinhLuc = gio;
			return cua[p];
		}

		@Override
		void doiXac(UUID cu, UUID moi) {
			if (phia.remove(cu) instanceof Integer p) phia.put(moi, p);
		}

		@Override
		Kq tinh(Canh c, double giay) {
			phia.keySet().removeIf(u -> !c.coQuai(u));
			song[0] = song[1] = 0;
			for (int p : phia.values()) song[p]++;
			if (tong[0] == 0 || tong[1] == 0) return Kq.DANG;
			if (song[0] == 0 && song[1] == 0) {
				if (dangCo) khop = true; // quá giờ thì cửa đã nhả thêm quái, nên hết cả hai tức là còn trong giờ
				dangCo = false;
				trongLuc = -1;
				return Kq.DANG;
			}
			dangCo = true;
			if (song[0] > 0 && song[1] > 0 || gio - sinhLuc < 3) {
				trongLuc = -1;
				return Kq.DANG;
			}
			int het = song[0] == 0 ? 0 : 1;
			if (trongLuc < 0) {
				trongLuc = gio;
				loi.add("Bầy " + TEN.get(het) + " đã sạch! Còn " + (int) cuaSo() + " giây để hạ nốt bầy " + TEN.get(1 - het) + ".");
			} else if (gio - trongLuc >= cuaSo()) {
				trongLuc = -1;
				if (++lech > so("lech", 2)) return Kq.HONG;
				int n = (int) so("goi", 3) + soNguoi / 2;
				for (int i = 0; i < n; i++) goi.add(cua[het]);
				loi.add("Chậm mất rồi, cửa " + TEN.get(het) + " lại nhả thêm quái.");
			}
			return Kq.DANG;
		}

		@Override
		Kq hetQuai(Canh c) {
			khop |= dangCo && tong[0] > 0 && tong[1] > 0;
			dangCo = false;
			return Kq.THANG;
		}

		@Override
		String viSao() {
			return "Hai bầy lệch nhịp quá nhiều lần";
		}

		@Override
		String viec() {
			return "Hai bầy đỏ và xanh ở hai cửa. Đánh mòn cả hai rồi hạ những con cuối trong " + (int) cuaSo() + " giây của nhau.";
		}

		@Override
		String dong() {
			return "Đỏ " + song[0] + " · xanh " + song[1] + (trongLuc >= 0 ? " · hạ nốt trong " + (int) Math.ceil(cuaSo() - gio + trongLuc) + " giây" : " · giữ hai bên bằng nhau");
		}
	}

	// ---------- im lặng ----------
	/** Mỗi đòn đánh gây ồn. Đầy thanh thì quái kéo thêm; vẫn đánh mà giữ được yên đủ lâu thì bầy ngủ gục. */
	static final class ImLang extends LuatCD {
		double on, yen;
		private double tuDanh;
		private int daGoi;
		private final Map<UUID, Integer> tickCuoi = new HashMap<>();

		ImLang(JsonObject so) {
			super(so);
		}

		@Override
		void moDot(Canh c) {
			on = yen = 0;
			tuDanh = 99;
			daGoi = 0;
			tickCuoi.clear();
		}

		/** Một đòn trúng; nhiều con trúng cùng tick (chiêu quét) chỉ tính một tiếng. */
		void danh(UUID ai, int tick, boolean cui) {
			Integer cu = tickCuoi.put(ai, tick);
			if (cu != null && cu == tick) return;
			on = Math.min(100, on + so("moi_don", 5) / theoNguoi(1, so("chia", 0.5), soNguoi) * (cui ? so("cui", 0.5) : 1));
			tuDanh = 0;
		}

		@Override
		Kq tinh(Canh c, double giay) {
			tuDanh += giay;
			if (on >= 100 && daGoi < so("toi_da", 4)) {
				daGoi++;
				on = so("sau_goi", 45);
				int n = (int) so("goi", 2) + soNguoi / 2;
				for (int i = 0; i < n; i++) goi.add(-1);
				loi.add("Ồn quá! Có thêm " + n + " con nghe tiếng kéo tới.");
			}
			if (tuDanh > so("tre", 1.2)) on = Math.max(0, on - so("tan", 8) * giay);
			if (on <= so("vach", 35) && tuDanh <= so("nhip_danh", 8) && !c.quai.isEmpty()) yen += giay;
			return yen >= so("giu", 40) ? Kq.THANG : Kq.DANG;
		}

		@Override
		String viec() {
			return "Mỗi đòn đều gây ồn, đánh lúc cúi người ồn một nửa. Đầy thanh thì quái kéo thêm; giữ dưới vạch " + (int) so("vach", 35) + " mà vẫn đánh thì bầy ngủ gục.";
		}

		@Override
		String dong() {
			return "Ồn " + thanh(on / 100) + " " + (int) Math.round(on) + (on <= so("vach", 35) ? tuDanh > so("nhip_danh", 8) ? " · yên quá lâu, đánh một đòn đi" : " · đang ru ngủ" : " · ngừng tay cho lắng")
				+ " " + (int) (yen / so("giu", 40) * 100) + "%";
		}
	}

	// ---------- liên trảm ----------
	/** Đồng hồ cát chạy cạn dần, mỗi con hạ được thêm giây, hạ liền tay thì thêm nhiều hơn. Chuỗi đủ dài là bầy vỡ trận; cạn cát là hỏng đợt. */
	static final class LienTram extends LuatCD {
		double cat;
		int chuoi;
		private double tuHa;

		LienTram(JsonObject so) {
			super(so);
		}

		int canChuoi() {
			return (int) Math.round(theoNguoi(so("chuoi", 10), so("chuoi_them", 2), soNguoi));
		}

		/** Giây được thêm khi hạ con thứ n của chuỗi. */
		double them(int n) {
			return (so("moi", 5) + so("moi_chuoi", 0.8) * Math.min(n - 1, 6)) / theoNguoi(1, so("chia", 0.2), soNguoi);
		}

		@Override
		void moDot(Canh c) {
			cat = so("dau", 45);
			chuoi = 0;
			tuHa = 0;
		}

		@Override
		void ha(UUID id, Cho o) {
			chuoi++;
			tuHa = 0;
			cat = Math.min(so("tran", 75), cat + them(chuoi));
			if (chuoi == canChuoi() / 2) loi.add("Chuỗi " + chuoi + "! Bầy bắt đầu nao núng.");
		}

		@Override
		Kq tinh(Canh c, double giay) {
			if (chuoi >= canChuoi()) return Kq.THANG;
			if (c.quai.isEmpty()) return Kq.DANG; // đang chờ quái ra thì cát không chảy, chuỗi không đứt
			cat -= giay;
			tuHa += giay;
			if (tuHa > so("dut", 8)) {
				if (chuoi >= 3) loi.add("Đứt chuỗi ở " + chuoi + ". Đánh yếu vài con trước rồi hạ liền một lượt.");
				chuoi = 0;
				tuHa = 0;
			}
			return cat <= 0 ? Kq.HONG : Kq.DANG;
		}

		@Override
		String viSao() {
			return "Cát đã chảy cạn";
		}

		@Override
		String viec() {
			return "Đồng hồ cát chỉ còn " + (int) so("dau", 45) + " giây, hạ quái để thêm giây. Hạ liền " + canChuoi() + " con, mỗi con cách nhau dưới " + (int) so("dut", 8) + " giây, là bầy vỡ trận.";
		}

		@Override
		String dong() {
			return "Cát còn " + dongHo(cat) + " · chuỗi " + chuoi + "/" + canChuoi() + (chuoi > 0 ? " · đứt sau " + (int) Math.ceil(so("dut", 8) - tuHa) + " giây" : "");
		}
	}
}
