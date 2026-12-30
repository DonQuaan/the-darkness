package dq2vukhi;

import dq2nen.Chu;
import dq2nen.Nhip2;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Móc Mình: chuột phải vào khối ở xa là được kéo tới đó, ngồi giữa đường thì buông.
 * Đường kéo tính một lần lúc bấm rồi đẩy đều từng tick, nên máy người chơi báo vị trí trễ cũng không bị kéo quá đích.
 */
public final class DongMocMinh implements Dong {
	/** Mỗi tick kéo nhiều nhất từng này khối; lớn hơn thì máy người chơi giật. */
	static final double TOC = 1.4;
	/** Dừng cách mặt khối từng này để không cắm đầu vào tường. */
	static final double CHUA = 0.6;
	/** Đích gần hơn thì không đáng móc, giữ chiêu lại. */
	static final double GAN = 3;
	/** Cú nhún cuối để leo lên được mép khối. */
	private static final double NHUN = 0.45;
	/** Sau khi thôi kéo còn đỡ rơi ít nhất TRE tick (máy người chơi báo về trễ), nhiều nhất DO tick. */
	private static final int TRE = 8, DO = 60;

	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		if (p.isPassenger()) {
			Chu.nhanh(p, "Xuống thú cưỡi rồi mới móc được", ChatFormatting.GRAY);
			return false;
		}
		ServerLevel w = p.level();
		Vec3 mat = p.getEyePosition();
		Vec3 cham = DongLaoChem.chamKhoi(p, mat, mat.add(p.getLookAngle().scale(d.p().so("tam"))));
		if (cham == null) {
			Chu.nhanh(p, "Móc không tới, hãy nhắm vào khối gần hơn", ChatFormatting.GRAY);
			return false;
		}
		Vec3 dich = diemDen(mat, cham);
		double cach = p.position().distanceTo(dich);
		if (cach < GAN) {
			Chu.nhanh(p, "Chỗ đó gần quá, cứ bước tới", ChatFormatting.GRAY);
			return false;
		}
		int buoc = soBuoc(cach);
		Vec3 v = moiNhip(p.position(), dich);
		int diem = Math.clamp((int) (mat.distanceTo(cham) * 2), 4, 48);
		for (int i = 1; i <= diem; i++) DongLaoChem.hat(w, d.he().hat(), mat.lerp(cham, (double) i / diem), 1, 0.02);
		DongLaoChem.tieng(w, cham, d, 1.4F);
		// lần móc mới làm vòng kéo cũ của cùng người tự dừng
		double[] nho = d.nho();
		double lan = ++nho[0];
		boolean[] thaNgoi = {!p.isShiftKeyDown()};
		boolean[] thoi = {false};
		p.resetFallDistance();
		// không đẩy ngay ở đây: nhịp đầu của vòng lặp chạy cuối chính tick này, hai gói trong một tick thì máy người chơi chỉ đi một bước
		Nhip2.lap(1, buoc + DO, i -> {
			if (nho[0] != lan || !DongLaoChem.conDuoc(p, w) || p.isPassenger()) return false;
			p.resetFallDistance();
			if (!thoi[0] && buong(thaNgoi, p.isShiftKeyDown())) thoi[0] = true;
			if (!thoi[0]) {
				DongLaoChem.day(p, vanTocNhip(v, i, buoc));
				if (i < buoc) DongLaoChem.hat(w, d.he().hat(), DongLaoChem.giua(p), 3, 0.2);
				else {
					DongLaoChem.tieng(w, p.position(), d, 1.0F);
					thoi[0] = true;
				}
				return true;
			}
			return i < TRE || !p.onGround();
		});
		return true;
	}

	// ---- tính toán, thử được ngoài game

	/** Chỗ kéo tới: lùi CHUA khối từ điểm móc về phía mắt người. */
	static Vec3 diemDen(Vec3 mat, Vec3 cham) {
		Vec3 toi = cham.subtract(mat);
		double dai = toi.length();
		return dai <= CHUA ? mat : mat.add(toi.scale((dai - CHUA) / dai));
	}

	/** Số tick kéo để đi hết quãng mà mỗi tick không quá TOC. */
	static int soBuoc(double cach) {
		return Math.max(1, (int) Math.ceil(cach / TOC - 1e-9));
	}

	/** Vận tốc đều cho từng tick trên đường từ tu tới den. */
	static Vec3 moiNhip(Vec3 tu, Vec3 den) {
		Vec3 d = den.subtract(tu);
		return d.scale(1.0 / soBuoc(d.length()));
	}

	/** Nhịp i của lượt kéo: đủ buoc nhịp đi đều, rồi một cú nhún để leo mép. */
	static Vec3 vanTocNhip(Vec3 v, int i, int buoc) {
		return i < buoc ? v : new Vec3(v.x * 0.15, NHUN, v.z * 0.15);
	}

	/** Chỉ buông khi người chơi MỚI ngồi xuống: đang ngồi sẵn lúc bấm thì phải đứng dậy rồi ngồi lại. */
	static boolean buong(boolean[] daDung, boolean ngoi) {
		if (!ngoi) daDung[0] = true;
		return ngoi && daDung[0];
	}
}
