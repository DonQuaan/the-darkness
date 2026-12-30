package dq2vukhi;

import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.Nhip2;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Mưa Tên: đánh dấu một vòng ở chỗ nhìn, lát sau "so" mũi tên trút xuống, chia đều cho những con còn đứng trong vòng. */
public final class DongMuaTen implements Dong {
	static final double BAN_KINH = 3;
	/** Vòng báo hiện trước khi mũi đầu rơi; mỗi mũi cách nhau NHIP tick. */
	static final int BAO = 15, NHIP = 2;
	private static final double CAO = 6;

	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		ServerLevel w = p.level();
		Vec3 tam = choNhin(p);
		if (tam == null) {
			Chu.nhanh(p, "Nhìn vào quái hoặc mặt đất trong " + (int) DongLaoChem.TAM_QUET + " khối", ChatFormatting.GRAY);
			return false;
		}
		int so = d.p().nguyen("so");
		double dame = GayDon.goc(p) * d.p().so("he");
		DongLaoChem.vong(w, d.he().hat(), tam, BAN_KINH);
		DongLaoChem.tieng(w, tam, d, 1.6F);
		// tên chỉ trúng con không bị khối che so với tâm vòng, không xuyên sàn hay xuyên tường
		Vec3 tren = tam.add(0, 0.5, 0), moc = DongLaoChem.chamKhoi(p, tam, tren) == null ? tren : tam;
		Nhip2.sau(BAO, () -> Nhip2.lap(NHIP, so, i -> {
			if (!DongLaoChem.conDuoc(p, w)) return false;
			if (i % 3 == 0) DongLaoChem.vong(w, d.he().hat(), tam, BAN_KINH);
			List<LivingEntity> ds = DongLaoChem.quanh(p, tam, tam, BAN_KINH, x -> DongLaoChem.chamKhoi(p, moc, DongLaoChem.giua(x)) == null);
			LivingEntity e = ds.isEmpty() ? null : ds.get(i % ds.size());
			Vec3 roi = e != null ? DongLaoChem.giua(e) : tam.add(diemRoi(i, so, BAN_KINH));
			for (int k = 0; k < 10; k++) DongLaoChem.hat(w, ParticleTypes.CRIT, roi.add(0, CAO * k / 10, 0), 1, 0.02);
			DongLaoChem.hat(w, d.he().hat(), roi, 8, 0.25);
			if (e != null) GayDon.don(p, e, dame);
			DongLaoChem.tieng(w, roi, d, 1.2F);
			return true;
		}));
		return true;
	}

	/** Chân con đang nhắm; không có thì chỗ tia nhìn chạm khối; nhìn vào khoảng không thì null. */
	private static @Nullable Vec3 choNhin(ServerPlayer p) {
		LivingEntity e = DongMocKeo.nham(p, DongLaoChem.TAM_QUET);
		if (e != null) return e.position();
		Vec3 mat = p.getEyePosition(), nhin = p.getLookAngle();
		Vec3 cham = DongLaoChem.chamKhoi(p, mat, mat.add(nhin.scale(DongLaoChem.TAM_QUET)));
		// lùi khỏi mặt khối một chút, nếu không tâm vòng nằm ngay trong khối
		return cham == null ? null : cham.subtract(nhin.scale(0.1));
	}

	/** Chỗ rơi của mũi thứ i khi không có ai trong vòng: rải theo góc vàng cho đều, không ra ngoài bán kính. */
	static Vec3 diemRoi(int i, int so, double r) {
		double xa = r * Math.sqrt((i + 0.5) / Math.max(1, so)), goc = i * 2.399963229728653;
		return new Vec3(Math.cos(goc) * xa, 0, Math.sin(goc) * xa);
	}
}
