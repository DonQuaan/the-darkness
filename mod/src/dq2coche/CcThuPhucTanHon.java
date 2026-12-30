package dq2coche;

import dq2nen.*;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.projectile.Projectile;

/** Thu phục tàn hồn: mỗi con tinh nhuệ có một điểm yếu; kết liễu đúng cách thì giữ được tàn hồn của nó, đổi ra nguyên liệu. */
public final class CcThuPhucTanHon implements CoChe {
	// lửa cháy tự giết thì game không tính công cho ai, nên cách thứ ba phải là chính người chơi ra đòn cuối
	private static final String[] CACH = {"nhảy lên chém đúng lúc đang rơi xuống", "hạ bằng tên hoặc đinh ba ném", "ra đòn cuối lúc nó đang bốc cháy"};

	@Override
	public void mo(KhungCoChe k) {
		double mau = k.so("mau", 30);
		int tran = k.nguyen("tran", 12), giaAn = k.nguyen("gia_an", 3), duocAn = k.nguyen("duoc_an", 2), giaThan = k.nguyen("gia_than", 5), duocThan = k.nguyen("duoc_than", 1);
		k.danhTrung((p, e, nguon, st) -> {
			// ghép thành phần chữ chứ không getString(): server chỉ có tiếng Anh, tên loài để máy người chơi tự dịch
			if (e.isAlive() && laTinhNhue(e, mau) && k.hoi(p, "yeu", 100))
				p.sendOverlayMessage(Chu.hien("Muốn giữ hồn ", ChatFormatting.LIGHT_PURPLE).append(e.getDisplayName()).append(": " + CACH[yeu(e)]));
		});
		k.haQuai((p, e, nguon) -> {
			if (!laTinhNhue(e, mau)) return;
			int y = yeu(e);
			var vat = nguon.getDirectEntity();
			if (!dung(y, vat == p && p.fallDistance > 0 && !p.onGround(), vat instanceof Projectile, e.isOnFire())) {
				if (k.hoi(p, "truot", 100)) Chu.nhanh(p, "Tàn hồn tan mất. Con này cần " + CACH[y] + ".", ChatFormatting.GRAY);
			} else if (k.tranGio(p, "hon", 1, tran) == 0) {
				if (k.hoi(p, "day", 100)) Chu.nhanh(p, "Giờ chơi này bạn đã thu đủ " + tran + " tàn hồn.", ChatFormatting.GRAY);
			} else {
				HoSo.congSo(p, k.khoa("hon"), 1);
				((ServerLevel) e.level()).sendParticles(ParticleTypes.SOUL, e.getX(), e.getY() + 1, e.getZ(), 16, 0.3, 0.6, 0.3, 0.03);
				Chu.chat(p, "Thu được một tàn hồn, đang giữ " + HoSo.docSo(p, k.khoa("hon")) + ". Đổi trong Sổ Thắp Đêm.", ChatFormatting.LIGHT_PURPLE);
			}
		});
		k.trang("minecraft:soul_lantern", (p, man) -> {
			man.them(Khoi.dong("Bạn đang giữ " + HoSo.docSo(p, k.khoa("hon")) + " tàn hồn. Quái tinh nhuệ hay từ " + (int) mau + " máu trở lên mới giữ được hồn, đánh một đòn là thấy điểm yếu của nó. Mỗi giờ chơi thu tối đa " + tran + "."));
			man.them(Khoi.the(giaAn + " tàn hồn lấy " + duocAn + " " + NguyenLieu.ten("dong_an")).mon("minecraft:paper").nut("an", "Đổi"));
			man.them(Khoi.the(giaThan + " tàn hồn lấy " + duocThan + " " + NguyenLieu.ten("than_hon")).mon("minecraft:soul_lantern").nut("than", "Đổi"));
		}, (p, nut) -> {
			if (!nut.equals("an") && !nut.equals("than")) return;
			boolean an = nut.equals("an");
			long con = conLai(HoSo.docSo(p, k.khoa("hon")), an ? giaAn : giaThan);
			if (con < 0) Chu.nhanh(p, "Chưa đủ tàn hồn.", ChatFormatting.RED);
			else {
				HoSo.ghiSo(p, k.khoa("hon"), con);
				k.qua(p, an ? "nl:dong_an" : "nl:than_hon", an ? duocAn : duocThan);
			}
			k.moTrang(p);
		});
	}

	private static boolean laTinhNhue(LivingEntity e, double mau) { return CcXuongGiaCongTheoGio.laDich(e) && tinhNhue(e.entityTags(), e.getMaxHealth(), mau); }

	/** Điểm yếu của đúng con này: enderman, breeze, wither gạt đạn; loài chịu lửa không đốt được; thủ vệ ở dưới nước thì chỉ còn cách ném. */
	private static int yeu(LivingEntity e) {
		boolean duoiNuoc = e instanceof Guardian;
		boolean gatDan = e.getType() == EntityTypes.ENDERMAN || e.getType() == EntityTypes.BREEZE || e.getType() == EntityTypes.WITHER;
		return yeu(e.getUUID().hashCode(), !duoiNuoc, !gatDan, !duoiNuoc && !e.fireImmune());
	}

	/** 0 chém lúc rơi, 1 đánh bằng đạn, 2 chết khi đang cháy; chỉ chọn trong những cách làm được với con ấy. */
	public static int yeu(int bam, boolean chemDuoc, boolean trungDan, boolean chayDuoc) {
		int[] chon = new int[3];
		int n = 0;
		if (chemDuoc) chon[n++] = 0;
		if (trungDan) chon[n++] = 1;
		if (chayDuoc) chon[n++] = 2;
		return n == 0 ? 0 : chon[Math.floorMod(bam, n)];
	}

	public static boolean dung(int yeu, boolean chemRoi, boolean tamXa, boolean dangChay) { return yeu == 0 ? chemRoi : yeu == 1 ? tamXa : dangChay; }

	/** Tinh nhuệ hoặc hung thần của thế giới, hay quái đủ máu; con của trận boss, raid, khu đấu, máy farm thì không tính. */
	public static boolean tinhNhue(Set<String> the, double mauToiDa, double san) {
		if (!CcChuoiSanMoi.tuDo(the)) return false;
		return mauToiDa >= san || the.stream().anyMatch(t -> t.startsWith("dqquai.hang.tinhnhue") || t.startsWith("dqquai.hang.hungthan"));
	}

	public static long conLai(long co, int gia) { return gia > 0 && co >= gia ? co - gia : -1; }
}
