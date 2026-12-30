package dq2vukhi;

import com.google.gson.JsonObject;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Qua2;
import dq2nen.Chu;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.HoSo;
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;
import org.jspecify.annotations.Nullable;

/** Bùa Câu: cá cắn nhanh hơn, giật trúng thì thỉnh thoảng kèm một phần quà riêng (mục "qua" của dq2/dong/cau_ca.json). */
public final class DongCauCa implements Dong {
	private static final String TRUOT = "dong.cau_ca.truot";
	/** Theo một lưỡi câu tối đa từng này tick; còn câu tiếp thì nhịp sau theo lại. */
	private static final int THEO = 6000;
	private static final @Nullable Field CHO = truong("timeUntilLured"), CAN = truong("nibble");

	/** Game không mở hai số chờ cá ra ngoài. Đổi tên ở bản game khác thì chỉ mất phần này, câu cá vẫn như thường. */
	static @Nullable Field truong(String ten) {
		try {
			Field f = FishingHook.class.getDeclaredField(ten);
			f.setAccessible(true);
			return f;
		} catch (ReflectiveOperationException | RuntimeException e) {
			Khoi2.LOG.warn("[2.0] bua cau khong doc duoc {} cua luoi cau", ten, e);
			return null;
		}
	}

	/**
	 * Thời gian chờ cá sau khi rút: chỉ rút lúc game vừa gieo lượt chờ mới (số tăng lên), đang đếm lùi thì để nguyên. Cần có Dụ Cá thì game gieo được
	 * cả số âm để lượt sau gieo lại, số đó không được đụng: ép lên 1 là cá cắn ngay.
	 */
	static int rutNgan(int truoc, int nay, double nhanh) {
		return nay > truoc && nay > 0 ? Math.max(1, (int) Math.round(nay * (1 - nhanh))) : nay;
	}

	/** Ra quà: trúng tỉ lệ, hoặc đây là lần thứ chac kể từ lần ra trước. */
	static boolean ra(long truot, double tiLe, int chac, double rut) {
		return truot + 1 >= chac || rut < tiLe;
	}

	/** Chọn theo trọng số; rut trong [0; 1). */
	static int chon(List<JsonObject> muc, double rut) {
		double tong = 0;
		for (JsonObject m : muc) tong += Json2.so(m, "nang", 1);
		double con = rut * tong;
		for (int i = 0; i < muc.size(); i++) {
			con -= Json2.so(muc.get(i), "nang", 1);
			if (con < 0) return i;
		}
		return muc.size() - 1;
	}

	@Override
	public void cam(Dung d) {
		ServerPlayer p = d.nguoi();
		FishingHook moc = p.fishing;
		if (CHO == null || CAN == null || moc == null || d.nho()[0] == moc.getId()) return;
		d.nho()[0] = moc.getId();
		theo(p, moc, d.p().so("nhanh"), d.he(), d.nho());
	}

	private static void theo(ServerPlayer p, FishingHook moc, double nhanh, He he, double[] nho) {
		int[] truoc = {0};
		Nhip2.lap(1, THEO, i -> {
			try {
				if (p.isRemoved() || !p.isAlive()) return false;
				if (moc.isRemoved()) {
					if (giatTrung(p, moc)) thuong(p, he);
					return false;
				}
				if (p.fishing != moc) return false;
				int nay = CHO.getInt(moc), moi = rutNgan(truoc[0], nay, nhanh);
				if (moi != nay) CHO.setInt(moc, moi);
				truoc[0] = moi;
				if (i == THEO - 1) nho[0] = 0;
				return true;
			} catch (IllegalAccessException e) {
				Khoi2.LOG.warn("[2.0] bua cau khong sua duoc luoi cau", e);
				return false;
			}
		});
	}

	/** Lưỡi câu biến mất lúc cá đang cắn, cần vẫn trên tay và còn trong tầm: người chơi đã giật được. */
	private static boolean giatTrung(ServerPlayer p, FishingHook moc) throws IllegalAccessException {
		return moc.getRemovalReason() == Entity.RemovalReason.DISCARDED && CAN.getInt(moc) > 0 && !Guc.dangGuc(p) && p.level() == moc.level() && p.distanceToSqr(moc) <= 1024
			&& (p.getMainHandItem().getItem() instanceof FishingRodItem || p.getOffhandItem().getItem() instanceof FishingRodItem);
	}

	private static void thuong(ServerPlayer p, He he) {
		JsonObject khai = Kho2.mot("dong", "cau_ca");
		JsonObject qua = khai == null ? null : khai.getAsJsonObject("qua");
		if (qua == null) return;
		long truot = HoSo.docSo(p, TRUOT);
		if (!ra(truot, Json2.so(qua, "ti_le", 0.1), Json2.nguyen(qua, "chac", 10), ThreadLocalRandom.current().nextDouble())) {
			HoSo.ghiSo(p, TRUOT, truot + 1);
			return;
		}
		List<JsonObject> muc = Json2.ds(qua, "muc");
		if (muc.isEmpty()) return;
		HoSo.ghiSo(p, TRUOT, 0);
		JsonObject m = muc.get(chon(muc, ThreadLocalRandom.current().nextDouble()));
		String ma = Json2.chu(m, "ma", "");
		int so = Json2.nguyen(m, "so", 1);
		if (ma.startsWith("nl:")) {
			long duoc = NguyenLieu.roi(p, ma.substring(3), so);
			if (duoc > 0) Chu.chat(p, "Bùa Câu móc thêm " + duoc + " " + NguyenLieu.ten(ma.substring(3)) + ".", ChatFormatting.AQUA);
		} else {
			Qua2.trao(p, ma, so, "Bùa Câu");
		}
		p.level().playSound(null, p.blockPosition(), he.tieng(), SoundSource.PLAYERS, 0.8f, 1.6f);
		p.level().sendParticles(he.hat(), p.getX(), p.getY() + 1, p.getZ(), 12, 0.4, 0.5, 0.4, 0.02);
	}
}
