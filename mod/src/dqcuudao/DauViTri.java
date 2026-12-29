package dqcuudao;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Dấu theo vị trí, chung cho mọi người chơi, để «đặt rồi lấy lại» không ra điểm.
 * Ô vừa đặt và ô vừa phá chỉ nhớ trong RAM (đầy thì quên ô cũ nhất). Ô từng đặt quặng tự rơi ra chính nó thì ghi đĩa cùng nhịp lưu
 * người chơi và không bao giờ quên: đầy thì lớp khối đó ngừng cho điểm.
 */
final class DauViTri {
	private static final Logger LOG = LoggerFactory.getLogger("dqcuudao");
	private static final int TRAN_NHO = 65_536;
	/** Trần của sổ ghi đĩa; bài thử tráo. */
	static int tranBen = 20_000;

	record Cho(String chieu, long o) {
		static Cho cua(Level w, BlockPos o) {
			return new Cho(w.dimension().identifier().toString(), o.asLong());
		}
	}

	private static final LinkedHashSet<Cho> DAT = new LinkedHashSet<>(), PHA = new LinkedHashSet<>(), BEN = new LinkedHashSet<>();
	private static boolean ban, daBaoDay;
	/** Tệp sổ có dòng không đọc được: không cho điểm ô nào và không ghi đè tệp. */
	private static boolean hong;
	/** Tệp của thế giới đang chạy; null khi chưa đọc (chưa ghi gì). */
	private static Path tep;

	private DauViTri() {}

	private static void nho(LinkedHashSet<Cho> tap, Cho c) {
		tap.remove(c);
		tap.add(c);
		if (tap.size() > TRAN_NHO) tap.removeFirst();
	}

	/** Ghi dấu một ô vừa được đặt khối; true = ô này chưa có ai đặt hay phá (trong cửa sổ nhớ). */
	static boolean dat(Cho c) {
		boolean moi = !DAT.contains(c) && !PHA.contains(c);
		nho(DAT, c);
		return moi;
	}

	/** Người chơi vừa phá (hay đũa vừa gỡ) khối ở ô này: khối đặt không còn đó nên gỡ cả hai dấu đặt; ô vẫn là ô vừa phá. */
	static void pha(Cho c) {
		DAT.remove(c);
		if (BEN.remove(c)) ban = true;
		nho(PHA, c);
	}

	/** Có người đặt khối ở ô này trong cửa sổ nhớ. Sổ ghi đĩa không tính ở đây: nó chỉ nói về quặng tự rơi ra chính nó. */
	static boolean daDat(Cho c) {
		return DAT.contains(c);
	}

	/** Ô nằm trong sổ ghi đĩa. */
	static boolean ben(Cho c) {
		return BEN.contains(c);
	}

	/** Khối quặng ở ô này không còn (bị thay); bài thử cũng dùng để trả ô của mình về chưa ai đặt. */
	static void boBen(Cho c) {
		if (BEN.remove(c)) ban = true;
	}

	/** Quặng tự rơi ra chính nó vừa được đặt ở ô này. */
	static void datBen(Cho c) {
		if (BEN.size() < tranBen && BEN.add(c)) ban = true;
		else if (!BEN.contains(c) && !daBaoDay) {
			daBaoDay = true;
			LOG.warn("[CuuDao] so vi tri quang da dat day ({}): quang tu roi ra chinh no ngung cho diem", tranBen);
		}
	}

	/** Được cho điểm quặng tự rơi ra chính nó ở ô này: chưa từng có người đặt và sổ còn chỗ. */
	static boolean sach(Cho c) {
		return !hong && BEN.size() < tranBen && !BEN.contains(c);
	}

	/**
	 * Pit-tông sắp đẩy các khối trong bi: dấu DỜI theo khối (không nhân ra), ô cũ thành ô vừa phá. Dấu ghi đĩa chỉ đi theo quặng tự rơi ra
	 * chính nó, nên máy bay chạy qua ô cũ không làm đầy sổ. Gom hết rồi mới ghi để dấu không lan dọc một hàng khối.
	 */
	static void day(Level w, List<BlockPos> bi, Direction huong, Predicate<BlockPos> quang) {
		if (DAT.isEmpty() && BEN.isEmpty()) return;
		List<BlockPos> dat = new ArrayList<>(), ben = new ArrayList<>();
		for (BlockPos o : bi) {
			Cho cu = Cho.cua(w, o);
			if (DAT.contains(cu)) dat.add(o);
			if (BEN.contains(cu) && quang.test(o)) ben.add(o);
		}
		for (BlockPos o : dat) {
			DAT.remove(Cho.cua(w, o));
			nho(PHA, Cho.cua(w, o));
		}
		for (BlockPos o : ben) BEN.remove(Cho.cua(w, o));
		for (BlockPos o : dat) nho(DAT, Cho.cua(w, o.relative(huong)));
		for (BlockPos o : ben) BEN.add(Cho.cua(w, o.relative(huong)));
		if (!ben.isEmpty()) ban = true;
	}

	static void doc(MinecraftServer s) {
		tep = s.getWorldPath(LevelResource.ROOT).resolve("quantri/cuudao-quang-dat.txt");
		BEN.clear();
		ban = false;
		daBaoDay = false;
		hong = false;
		if (!Files.exists(tep)) return;
		try {
			for (String dong : Files.readAllLines(tep)) {
				if (dong.isBlank()) continue;
				int c = dong.indexOf(' ');
				if (c <= 0) throw new NumberFormatException("dong khong dung dang «chieu so»: " + dong);
				BEN.add(new Cho(dong.substring(0, c), Long.parseLong(dong.substring(c + 1).trim())));
			}
		} catch (IOException | NumberFormatException e) {
			// giữ nguyên tệp hỏng để còn xem lại; không cho điểm vì không biết ô nào đã đặt
			LOG.error("[CuuDao] khong doc duoc {}, quang tu roi ra chinh no ngung cho diem: {}", tep, e.toString());
			tep = null;
			hong = true;
		}
	}

	/** Đã đọc sổ của thế giới đang chạy; bài thử đọc. */
	static boolean daDoc() {
		return tep != null;
	}

	static int soBen() {
		return BEN.size();
	}

	/** Chỉ ghi khi có dấu mới; gọi lúc lưu người chơi và lúc dừng. */
	static void ghi() {
		if (!ban || tep == null) return;
		List<String> dong = new ArrayList<>(BEN.size());
		for (Cho c : BEN) dong.add(c.chieu() + " " + c.o());
		try {
			Files.createDirectories(tep.getParent());
			Path tam = tep.resolveSibling(tep.getFileName() + ".tmp");
			Files.write(tam, dong);
			Files.move(tam, tep, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			ban = false;
		} catch (IOException e) {
			LOG.error("[CuuDao] khong ghi duoc {}: {}", tep, e.toString());
		}
	}

	/** Bỏ dấu trong RAM (bài thử); sổ ghi đĩa giữ nguyên. */
	static void xoaNho() {
		DAT.clear();
		PHA.clear();
	}

	static void xoaHet() {
		xoaNho();
		BEN.clear();
		ban = false;
		hong = false;
		tep = null;
	}

	/** Bài thử: quên rồi đọc lại sổ từ đĩa, như sau khi khởi động lại. */
	static void napLai(ServerLevel w) {
		xoaHet();
		doc(w.getServer());
	}
}
