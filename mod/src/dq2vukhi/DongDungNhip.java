package dq2vukhi;

import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.Nhip2;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Đúng Nhịp: nhát sau cách nhát trước nhip tick (xê xích cua) thì lên một nấc, mỗi nấc cộng cong, tối đa toi_da nấc; lệch nhịp là về đầu.
 * nho: [0] tick của nhát trước cộng 1 (0 là chưa đánh), [1] nấc hiện tại.
 */
public final class DongDungNhip implements Dong {
	/** Nấc mà nhát đánh lúc tick nay được hưởng; không ghi gì. Cùng tick với nhát trước (quét lan) thì giữ nấc. */
	static int nac(double[] nho, int nay, int nhip, int cua, int toiDa) {
		if (nho[0] <= 0) return 0;
		int cach = nay + 1 - (int) nho[0];
		if (cach == 0) return (int) nho[1];
		return Math.abs(cach - nhip) <= cua ? Math.min(toiDa, (int) nho[1] + 1) : 0;
	}

	/** Chốt một nhát; trả nấc mới, hoặc -1 khi tick này đã chốt rồi. */
	static int ghi(double[] nho, int nay, int nhip, int cua, int toiDa) {
		if (nho[0] == nay + 1) return -1;
		int n = nac(nho, nay, nhip, cua, toiDa);
		nho[0] = nay + 1;
		nho[1] = n;
		return n;
	}

	/** Lời nhắc khi nhát cách nhát trước cach tick bị lệch nhịp; null khi đều, hoặc là nhát mở trận (nghỉ hơn ba nhịp). */
	static String loiLech(int cach, int nhip, int cua) {
		if (cach <= 0 || cach > 3 * nhip || Math.abs(cach - nhip) <= cua) return null;
		return cach < nhip ? "Đúng Nhịp: vội quá, chờ thêm chút rồi hãy đánh" : "Đúng Nhịp: chậm mất rồi, đánh sớm hơn chút";
	}

	@Override
	public double he(Dung d, LivingEntity nan) {
		return 1 + d.p().so("cong") * nac(d.nho(), Nhip2.tick(), d.p().nguyen("nhip"), d.p().nguyen("cua"), d.p().nguyen("toi_da"));
	}

	@Override
	public void trung(Dung d, LivingEntity nan, DamageSource s, float st) {
		danh(d, nan);
	}

	/** Nhát kết liễu cũng giữ nhịp; quái ngã vì chiêu phụ thì không tính là một nhát. */
	@Override
	public void ha(Dung d, LivingEntity nan) {
		if (!GayDon.dang()) danh(d, nan);
	}

	private static void danh(Dung d, LivingEntity nan) {
		ServerPlayer p = d.nguoi();
		int toiDa = d.p().nguyen("toi_da"), nhip = d.p().nguyen("nhip"), cua = d.p().nguyen("cua"), nay = Nhip2.tick();
		int cach = d.nho()[0] > 0 ? nay + 1 - (int) d.nho()[0] : 0;
		int n = ghi(d.nho(), nay, nhip, cua, toiDa);
		if (n > 0) {
			Chu.nhanh(p, "Đúng Nhịp " + n + "/" + toiDa, ChatFormatting.GOLD);
			if (nan.level() instanceof ServerLevel w) DongCuongMau.hien(w, nan, d.he(), 2 * n, 0.4F, 0.7F + 0.1F * n);
		} else if (n == 0) {
			String loi = loiLech(cach, nhip, cua);
			if (loi != null) Chu.nhanh(p, loi, ChatFormatting.GRAY);
		}
	}
}
