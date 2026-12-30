package dq2vukhi;

import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.Nhip2;
import dqchung.Guc;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Chuột phải mở sổ: kẻ đầu tiên trúng đòn thành con nợ, sát thương đánh vào nó trong lúc sổ mở được ghi lại, hết giờ nó chịu thêm một phần số ấy
 * trong một đòn.
 */
public final class DongGhiNo implements Dong {
	/** Một lần đòi không quá từng này lần sát thương gốc của món. */
	static final double TRAN = 8;

	/** nho: [0] tick đóng sổ (0 là sổ đóng), [1] id con nợ, [2] sát thương đã ghi. */
	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		int lau = d.p().nguyen("lau"), het = Nhip2.tick() + lau;
		double[] n = d.nho();
		n[0] = het;
		n[1] = 0;
		n[2] = 0;
		double phan = d.p().so("phan"), goc = GayDon.goc(p);
		He he = d.he();
		DongGaiChong.hien(p, he, 12, 0.8f);
		Chu.nhanh(p, "Ghi Nợ: đánh một kẻ trong " + ChayDong.giay(lau) + " giây, hết giờ đòi thêm", ChatFormatting.GOLD);
		Nhip2.sau(lau, () -> doiNo(p, n, het, phan, goc, he));
		return true;
	}

	@Override
	public void trung(Dung d, LivingEntity nan, DamageSource s, float st) {
		double[] n = d.nho();
		if (Nhip2.tick() >= n[0] || !GayDon.duoc(d.nguoi(), nan)) return;
		if (ghi(n, nan.getId(), st)) DongGaiChong.hien(nan, d.he(), 3, 0);
	}

	private static void doiNo(ServerPlayer p, double[] n, int het, double phan, double goc, He he) {
		if (n[0] != het) return;
		n[0] = 0;
		if (p.isRemoved() || !p.isAlive() || Guc.dangGuc(p)) return;
		double tien = tien(n[2], phan, goc);
		if (tien <= 0) Chu.nhanh(p, "Ghi Nợ: hết giờ mà chưa đánh trúng ai", ChatFormatting.GRAY);
		else if (p.level().getEntity((int) n[1]) instanceof LivingEntity e && DongGaiChong.conDanh(p, e)) {
			DongGaiChong.hien(e, he, 30, 1f);
			if (DongGaiChong.danhPhu(p, e, tien)) Chu.nhanh(p, "Ghi Nợ: đòi thêm " + Math.max(1, Math.round(tien)) + " sát thương", ChatFormatting.GOLD);
			else Chu.nhanh(p, "Ghi Nợ: con nợ đang không nhận đòn, mất lượt đòi", ChatFormatting.GRAY);
		} else Chu.nhanh(p, "Ghi Nợ: con nợ đã gục hoặc đi mất, không đòi được", ChatFormatting.GRAY);
	}

	/** Ghi một đòn đánh vào kẻ id; kẻ đầu tiên là con nợ, đòn vào kẻ khác không tính. */
	static boolean ghi(double[] n, int id, double st) {
		if (!(st > 0) || !Double.isFinite(st)) return false;
		if (n[1] == 0) n[1] = id;
		if (n[1] != id) return false;
		n[2] += st;
		return true;
	}

	/** Số đòi thêm: một phần của số đã ghi, không quá trần theo sát thương gốc. */
	static double tien(double daGhi, double phan, double goc) {
		double x = Math.min(daGhi * phan, goc * TRAN);
		return x > 0 ? x : 0;
	}
}
