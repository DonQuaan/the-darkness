package dqcosu;

import dqchung.CongTac;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Đào thử, hiện hòm, mở hòm. */
final class Hom {
	static final String TRUOT = "Đất ở đây chưa ai động tới.";
	static final String CO_HOM = "Có một cái hòm ngay trước mặt bạn.";
	static final String CHO = "Chờ một chút rồi đào tiếp.";
	static final String CHUA_DUOC = "Lúc này bạn chưa đào được.";

	/** Cửa sang L4, bài thử tráo. */
	static BiConsumer<SoSu.Vu, ServerPlayer> khep = Luan::khep;

	/** Nhịp của lần đào thử gần nhất, theo người. */
	static final Map<UUID, Integer> LAN = new HashMap<>();

	private Hom() {}

	/** Trả câu cần hiện cho người bấm (trúng hay trượt); null chỉ khi hệ tắt hay sổ ngưng. */
	static @Nullable String daoThu(ServerPlayer p) {
		if (!CongTac.bat("cosu") || DqCoSu.may == null || SoSu.so.ngung) return null;
		if (!HoKhai.duocLam(p)) return CHUA_DUOC;
		int now = DqCoSu.may.getTickCount();
		Integer truoc = LAN.get(p.getUUID());
		if (truoc != null && now - truoc < CauHinh.daoCachGiay * 20) return CHO;
		LAN.put(p.getUUID(), now);
		ServerLevel w = DqCoSu.may.overworld();
		if (p.level().dimension() != Level.OVERWORLD) return TRUOT;
		double ban = CauHinh.banKinhChon;
		for (SoSu.Vu v : SoSu.so.vu) {
			double dx = p.getX() - v.cx - 0.5, dz = p.getZ() - v.cz - 0.5;
			if (v.tt != SoSu.TrangThai.LUAN || dx * dx + dz * dz > ban * ban) continue;
			BlockPos cho = p.blockPosition().relative(p.getDirection());
			// quay mặt vào tường thì hòm nằm ngay chỗ đứng để còn bấm được
			if (!w.getBlockState(cho).getCollisionShape(w, cho).isEmpty()) cho = p.blockPosition();
			v.hom = cho;
			SoSu.luu();
			VatSu.soat(w);
			return CO_HOM;
		}
		return TRUOT;
	}

	static boolean mo(ServerPlayer p, SoSu.Vu v) {
		if (!CongTac.bat("cosu") || DqCoSu.may == null || SoSu.so.ngung || v.tt != SoSu.TrangThai.LUAN || v.hom == null || !HoKhai.duocLam(p)) return false;
		// bỏ hòm trước khi khép: bấm lần hai không khép thêm
		v.hom = null;
		khep.accept(v, p);
		SoSu.luu();
		VatSu.soat(DqCoSu.may.overworld());
		return true;
	}
}
