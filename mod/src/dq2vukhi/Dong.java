package dq2vukhi;

import dq2nen.He;
import dq2nen.loi.ThamSo;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Một dòng riêng của vũ khí hoặc công cụ, khai ở dq2/dong/&lt;mã&gt;.json ("lop": "dq2vukhi.DongXxx"). Một đối tượng dùng chung; trạng thái từng người để ở
 * d.nho. Gây sát thương chỉ qua GayDon.don; không đặt, phá khối nào người chơi không tự phá được.
 */
public interface Dong {
	/** Bối cảnh: ai cầm, món nào, tham số nào. nho sống tới khi người chơi thoát. */
	record Dung(ServerPlayer nguoi, ItemStack mon, String ma, int bac, He he, ThamSo p, double[] nho) {}

	/** Đánh trúng bằng món này, st là số TRƯỚC giáp, cùng đơn vị với GayDon.don; máu mất thật thì hỏi LopDon.vuaMat(nan). Đòn do GayDon phát thì không gọi. */
	default void trung(Dung d, LivingEntity nan, DamageSource s, float st) {}

	default void ha(Dung d, LivingEntity nan) {}

	/** Bị đánh khi đang cầm. */
	default void biDanh(Dung d, LivingEntity ke, float st) {}

	/**
	 * Hệ số sát thương thêm của đòn đang tính, trong [0,8; 1,5]. Riêng ba dòng dam_lung, cuong_mau, ket_lieu có trần bằng 1 + "den" của "he"
	 * trong khuôn (không thấp hơn 1,5), vì chúng chỉ ăn khi vào đúng thế; nhiều dòng cùng ăn thì tích không vượt 1,5 hoặc dòng mạnh nhất trong ba dòng ấy, lấy số lớn hơn.
	 */
	default double he(Dung d, LivingEntity nan) {
		return 1;
	}

	/** Chuột phải; trả true là đã dùng (khung lo hồi chiêu theo tham số "hoi" tính bằng tick). */
	default boolean dung(Dung d) {
		return false;
	}

	default void phaKhoi(Dung d, BlockPos o, BlockState cu) {}

	/** Mỗi 20 tick khi đang cầm. */
	default void cam(Dung d) {}
}
