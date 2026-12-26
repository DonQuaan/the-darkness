package dqkhu;

import dqchung.CongTac;
import dqchung.HeSoMoi;
import dqchung.HoSo;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;

/** Đèn Lồng và phúc theo số ô sáng. */
final class Den {
	static final Identifier MA_TIM = Identifier.fromNamespaceAndPath("the-darkness", "khu/tim");
	private static final String SO_CAP = "khu.den";
	private static final double GAY_MOI_CAP = 0.01;
	private static final double CHIU_MOI_CAP = 0.008;
	/** Hai nguồn số liệu từ bàn cờ; bài thử thay được. */
	static IntSupplier soSang = BanCo::soSang;
	static Predicate<ServerPlayer> oChim = BanCo::chim;

	private Den() {}

	static void dangKy() {
		HeSoMoi.dangKyGay("khu.phuc", 0.08, Den::phucGay);
		HeSoMoi.dangKyGay("khu.den", 0.10, Den::gay);
		HeSoMoi.dangKyChiu("khu.den", 0.08, Den::chiu);
		TuKiemDen.khoiDong();
	}

	static int cap(ServerPlayer p) {
		return (int) Math.max(0, Math.min(HoSo.docSo(p, SO_CAP), CauHinh.denToiDa));
	}

	/** Lên một cấp. Thiếu XP hoặc Tàn Tinh, hay đã tối đa, thì không trừ gì và trả false. */
	static boolean nang(ServerPlayer p) {
		if (!CongTac.bat("khu")) return false;
		int moi = cap(p) + 1;
		if (moi > CauHinh.denToiDa) return false;
		long giaXp = (long) CauHinh.denXp * moi * moi;
		long giaTt = (long) CauHinh.denTt * moi;
		long xp = diemXp(p);
		if (xp < giaXp || HoSo.tanTinh(p) < giaTt) return false;
		HoSo.truTanTinh(p, giaTt);
		datXp(p, xp - giaXp);
		HoSo.ghiSo(p, SO_CAP, moi);
		return true;
	}

	/** XP đang có, tính từ cấp và phần lẻ (totalExperience không trừ khi tiêu cấp). */
	private static long diemXp(ServerPlayer p) {
		long tong = Math.round((double) p.experienceProgress * p.getXpNeededForNextLevel());
		for (int c = 0; c < p.experienceLevel; c++) tong += xpCuaCap(c);
		return tong;
	}

	private static void datXp(ServerPlayer p, long diem) {
		int c = 0;
		while (diem >= xpCuaCap(c)) diem -= xpCuaCap(c++);
		p.setExperienceLevels(c);
		p.setExperiencePoints((int) diem);
	}

	/** XP để đi từ cấp c lên c+1, theo bảng của trò chơi gốc. */
	private static int xpCuaCap(int c) {
		if (c >= 30) return 112 + (c - 30) * 9;
		return c >= 15 ? 37 + (c - 15) * 5 : 7 + c * 2;
	}

	static CauHinh.Phuc phucTheoO(int n) {
		var muc = CauHinh.phuc.floorEntry(n);
		return muc == null ? new CauHinh.Phuc(0, 0) : muc.getValue();
	}

	private static boolean coPhuc() {
		return CongTac.bat("khu") && CongTac.bat("khu.phuc");
	}

	/** Phúc: chỉ lên quái. */
	private static double phucGay(ServerPlayer p, LivingEntity nan) {
		return nan instanceof Enemy && coPhuc() ? phucTheoO(soSang.getAsInt()).satThuong() : 0;
	}

	/** Cấp Đèn đang có hiệu lực: 0 khi tắt, ngoài Overworld hay ngoài ô chìm. */
	private static int capHieuLuc(ServerPlayer p) {
		return CongTac.bat("khu") && p.level().dimension() == Level.OVERWORLD && oChim.test(p) ? cap(p) : 0;
	}

	static double gay(ServerPlayer p, LivingEntity nan) {
		return capHieuLuc(p) * GAY_MOI_CAP;
	}

	static double chiu(ServerPlayer p) {
		return capHieuLuc(p) * CHIU_MOI_CAP;
	}

	/** Gọi mỗi giây. Modifier tạm: không lưu vào người chơi, tắt thì gỡ. */
	static void capNhatTim(ServerPlayer p) {
		AttributeInstance a = p.getAttribute(Attributes.MAX_HEALTH);
		if (a == null) return;
		int mau = coPhuc() ? phucTheoO(soSang.getAsInt()).mau() : 0;
		AttributeModifier cu = a.getModifier(MA_TIM);
		if (mau == 0) {
			if (cu != null) a.removeModifier(MA_TIM);
		} else if (cu == null || cu.amount() != mau) {
			a.addOrUpdateTransientModifier(new AttributeModifier(MA_TIM, mau, AttributeModifier.Operation.ADD_VALUE));
		}
	}
}
