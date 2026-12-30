package dq2quai;

import dq2nen.He;
import dq2nen.loi.ThamSo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * Một nết (cách cư xử) của quái, khai ở dq2/net/&lt;mã&gt;.json ("lop": "dq2quai.NetXxx"). Một đối tượng dùng chung cho mọi con; trạng thái của từng con
 * để trong c.nho (mất khi con quái rời vùng nạp, chấp nhận được). Không thay goal, không quét quá 16 khối; khối chỉ đặt tạm qua KhoiTam.
 * Con đang bị khoá (SoQuai.dangKhoa: trận kéo nó tới lõi hay tới xe, bầy đang tháo chạy, kẻ cắp ôm đồ) là đang do bên khác lái: nết không đặt
 * mục tiêu, đường đi hay vị trí cho nó, đòn đánh tại chỗ thì vẫn ra.
 */
public interface Net {
	/** Bối cảnh một con quái đang sống. */
	final class Con {
		public final Mob m;
		public final String ma;
		public final He he;
		/** Tham số của nết này trên loài này. */
		public final ThamSo p;
		/** Bốn số tuỳ nết dùng: hồi chiêu, đếm, cờ. Ban đầu 0. */
		public final int[] nho = new int[4];

		public Con(Mob m, String ma, He he, ThamSo p) {
			this.m = m;
			this.ma = ma;
			this.he = he;
			this.p = p;
		}

		public ServerLevel w() {
			return (ServerLevel) m.level();
		}
	}

	/** Mỗi 10 tick; nay là Nhip2.tick(). */
	void nhip(Con c, int nay);

	/** Con này vừa đánh trúng nan. */
	default void danhTrung(Con c, LivingEntity nan, float st) {}

	/** Hệ số sát thương con này phải chịu (1 = như thường, 0,3 = giáp cứng). Chạy trên đường nóng. */
	default double chiu(Con c, DamageSource s) {
		return 1;
	}

	default void chet(Con c, DamageSource s) {}

	/** Lúc vừa sinh (gắn đồ, chỉnh chỉ số nhỏ). */
	default void sinh(Con c) {}
}
