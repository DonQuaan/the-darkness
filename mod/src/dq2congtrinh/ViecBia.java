package dq2congtrinh;

import dq2nen.Chu;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** Bia: chuyện "su" của công trình chia từng câu lên các tấm bia; đọc đủ là xong, thứ tự nào cũng được. */
public final class ViecBia implements KieuViec {
	static final int BIA_TOI_DA = 6;

	/** Mỗi câu một mảnh; quá toiDa câu thì phần dư dồn vào mảnh cuối. */
	static List<String> tachCau(String su, int toiDa) {
		List<String> ra = new ArrayList<>();
		for (String s : su.strip().split("(?<=[.!?…])\\s+")) {
			if (s.isBlank()) continue;
			if (ra.size() < toiDa) ra.add(s.strip());
			else ra.set(toiDa - 1, ra.get(toiDa - 1) + " " + s.strip());
		}
		return ra;
	}

	/** Số mảnh chữ tối đa: không quá số mốc có thật, để không tấm bia nào bị rải bừa vào chỗ khó tới. Không có mốc nào thì rải quanh tâm. */
	static int soBia(int soMoc) {
		return soMoc > 0 ? Math.min(BIA_TOI_DA, soMoc) : BIA_TOI_DA;
	}

	@Override
	public Phien mo(Cho c, ServerPlayer nguoiDau) {
		int moc = c.moc("bia").size();
		if (moc == 0) moc = c.moc("be").size();
		List<String> cau = tachCau(ViecCT.xoay(Json2.chu(c.o(), "su", ""), c.quay()), soBia(moc));
		if (cau.isEmpty()) cau = List.of("Chữ trên bia đã mòn gần hết, chỉ còn một vệt khói đèn.");
		List<String> chu = cau;
		List<Vec3> o = ViecDiTich.diem(c, chu.size(), chu.size(), "bia", "be");
		for (int i = 0; i < o.size(); i++) ViecCT.moc(c, i, o.get(i), "chiseled_stone_bricks", "Bia " + (i + 1));
		BitSet daDoc = new BitSet();
		return new Phien() {
			@Override
			public KetQua nhip(int tuoi, List<ServerPlayer> trong) {
				return daDoc.cardinality() >= o.size() ? KetQua.XONG : KetQua.DANG;
			}

			@Override
			public void bam(ServerPlayer p, int i) {
				if (i < 0 || i >= o.size()) return;
				boolean moi = !daDoc.get(i);
				daDoc.set(i);
				Chu.chat(p, "Bia " + (i + 1) + "/" + o.size() + ": " + chu.get(i), ChatFormatting.WHITE);
				if (!moi) return;
				ViecDiTich.keu(c, o.get(i), SoundEvents.BOOK_PAGE_TURN.value(), 1.0F);
				int con = o.size() - daDoc.cardinality();
				Chu.nhanh(p, con > 0 ? "Còn " + con + " tấm bia chưa đọc" : "Bạn đã đọc hết chữ trên bia", ChatFormatting.GOLD);
			}

			@Override
			public String nhac() {
				return "Tìm và đọc đủ " + o.size() + " tấm bia ở đây.";
			}

			@Override
			public void don() {
				ViecCT.goMoc(c);
			}
		};
	}
}
