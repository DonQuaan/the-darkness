package dqboss;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Trả Lễ: đánh trả đủ số viên đạn về phía boss thì nó choáng. Boss không có chiêu trả đạn thì thỉnh thoảng tự thả một quả cầu chậm. */
final class CpTraDanDu implements CachPha {
	static final String KHUON = "tra_dan";
	/** Quả cầu tự thả đầu tiên, tính từ đầu trận. */
	static final int THA_DAU = 200;
	/** Hai quả tự thả cách nhau 25 giây. */
	static final int CACH_THA = 500;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Le(t, p.nguyen("so"), p.nguyen("choang"));
	}

	/** Ở giai đoạn gd boss có chiêu trả đạn chưa, kể cả nằm trong chiêu ghép. */
	static boolean coTraDan(@Nullable JsonObject boss, int gd) {
		if (boss == null) return false;
		for (JsonObject c : Json2.ds(boss, "chieu")) {
			if (Json2.nguyen(c, "gd", 1) > gd) continue;
			if (KHUON.equals(Json2.chu(c, "modun", "")) || c.has("ghep") && Json2.dsChu(c, "ghep").contains(KHUON)) return true;
		}
		return false;
	}

	/** Số đạn đã trả sau một quả nữa; mo là cách phá đang mở. */
	static int dem(int cu, boolean mo, int so) {
		return mo && cu < so ? cu + 1 : cu;
	}

	/** Lượt chiêu của quả cầu tự thả: mọi số lấy mặc định của khuôn, hình theo hệ của boss. */
	static LuotChieu luot(JsonObject khai, String he) {
		JsonObject o = new JsonObject();
		o.addProperty("ten", "Trả Lễ");
		return new LuotChieu(khai, o, He.cua(he));
	}

	/** Quả đang tụ phải bỏ khi boss choáng, đang thở, hay đang lắng nghe (Im Lặng): lúc nghe mà quả bay ra là dụ người ta đánh. */
	static boolean phaiBo(boolean choang, int tho, boolean dangNghe) {
		return choang || tho > 0 || dangNghe;
	}

	/** Quả cầu tự thả chạy như việc nền, ngoài bộ bọc chiêu của boss, nên tự giữ lỗi lại. */
	static final class Qua implements Chieu.Dien {
		private final Chieu.Dien trong;
		private boolean bo;
		private boolean roiTay;

		Qua(Chieu.Dien trong) {
			this.trong = trong;
		}

		/** Còn đang tụ trước ngực boss, chưa bay. */
		boolean dangTu() {
			return !bo && !roiTay;
		}

		@Override
		public boolean tick(int i) {
			if (bo) return false;
			try {
				boolean con = trong.tick(i);
				if (!con) roiTay = true;
				return con;
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] qua cau tra le loi", e);
				dut();
				return false;
			}
		}

		@Override
		public void dut() {
			if (bo) return;
			bo = true;
			try {
				trong.dut();
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] qua cau tra le khong don duoc", e);
			}
		}
	}

	private static final class Le implements Dang {
		private final Tran t;
		private final int so;
		private final int choang;
		private final CpCanDu.SoPha sp = new CpCanDu.SoPha(80);
		private final Set<UUID> daNhac = new HashSet<>();
		private int nay;
		private int daTra;
		private int lucTha = THA_DAU;
		private int gdDaXet = -1;
		private boolean coDan;
		private @Nullable Qua qua;

		Le(Tran t, int so, int choang) {
			this.t = t;
			this.so = so;
			this.choang = choang;
		}

		private boolean mo() {
			return !t.xong && t.boss != null && sp.duoc(nay, t.mienChoang) && !t.dangChoang();
		}

		@Override
		public void nhip(int tuoi) {
			if (t.xong || t.boss == null || !t.boss.isAlive() || t.gan.isEmpty()) return;
			nay++;
			// boss đang choáng, đang thở hay đang nghe thì không được ném: bỏ quả đang tụ, xong rồi tụ lại
			if (qua != null && qua.dangTu() && phaiBo(t.dangChoang(), t.choangTho, t.khongChem)) {
				qua.dut();
				lucTha = nay;
			}
			if (daTra >= so) {
				if (sp.ghi(nay, t.pha(choang, "Đạn dội về đủ rồi! " + t.loai.ten + " loạng choạng, xông vào đánh!", null), 0)) daTra = 0;
				return;
			}
			if (!mo()) return;
			if (gdDaXet != t.gd) {
				gdDaXet = t.gd;
				coDan = coTraDan(Kho2.mot("boss", t.loai.ma), t.gd);
			}
			CpCanDu.nhac(t, daNhac, p -> coDan ? "Đánh cho quả cầu sáng của nó bay ngược lại, đủ " + so + " quả là nó choáng!"
				: "Thỉnh thoảng nó thả cầu chậm: đánh trả đủ " + so + " quả là nó choáng!");
			veDem();
			if (!coDan && nay >= lucTha && tha()) lucTha = nay + CACH_THA;
		}

		/** Vòng đốm trên đầu boss: đốm trắng là quả đã trả, đốm màu là quả còn thiếu. */
		private void veDem() {
			if (nay % 4 != 0) return;
			Vec3 tam = t.dinh().add(0, 0.6, 0);
			double r = t.boss.getBbWidth() * 0.5 + 0.4;
			for (int i = 0; i < so; i++) {
				Vec3 c = CpCanDu.choVong(tam, i, so, nay * 0.08, r);
				if (i < daTra) Ve.hat(t.w, ParticleTypes.END_ROD, c, 1, 0, 0);
				else Ve.hat(t.w, Ve.bui(t.loai.rgb, 1.2), c, 1, 0, 0);
			}
		}

		/** false: lúc này chưa thả được, nhịp sau thử lại. */
		private boolean tha() {
			// khongChem: boss đang lắng nghe (Im Lặng), thả cầu lúc này là dụ người ta đánh
			if (t.dang != null || t.thu || t.khongChem || t.batTu > 0 || t.choangTho > 0 || t.dangAn()) return false;
			MoDun md = DlChieu.khuon(KHUON);
			JsonObject khai = Kho2.mot("modun", KHUON);
			if (md == null || khai == null) return false;
			JsonObject boss = Kho2.mot("boss", t.loai.ma);
			qua = new Qua(md.dung(t, luot(khai, boss == null ? "tro" : Json2.chu(boss, "he", "tro"))));
			t.nen(qua);
			return true;
		}

		@Override
		public void viec(String viec, ServerPlayer p) {
			if (!KHUON.equals(viec) || t.xong || t.boss == null || sp.het() || daTra >= so) return;
			int moi = dem(daTra, mo(), so);
			if (moi == daTra) {
				Chu.nhanh(p, "Chưa phải lúc, quả này không tính.", ChatFormatting.GRAY);
				return;
			}
			daTra = moi;
			for (ServerPlayer x : t.gan) Chu.nhanh(x, "Đạn trả về: " + daTra + "/" + so, ChatFormatting.GOLD);
			Ve.am(t.w, t.boss.position(), SoundEvents.NOTE_BLOCK_BELL, 1.5, 0.8 + 0.2 * daTra);
		}

		@Override
		public void don() {
			if (qua != null) qua.dut();
			qua = null;
			daNhac.clear();
			daTra = 0;
		}
	}
}
