package dqchung;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Trần xây của thế giới thường là do datapack đặt (dimension_type), nâng được nhưng hạ là mất khối: game bỏ mọi phần chunk nằm ngoài
 * chiều cao rồi lưu đè. Lớp này nhớ trần cao nhất từng dùng trong thế giới và không cho mở thế giới bằng một trần thấp hơn.
 */
public final class TranCao {
	private static final Logger LOG = LoggerFactory.getLogger("the-darkness");
	/** Trần của game gốc. Tệp vùng ghi từ trước lấy số này làm nghĩa "tới hết trời". */
	public static final int GOC = 319;
	private static final int HET_TROI = 1 << 20;
	static final String TEP = "quantri/tran-cao.json", KHOA = "minecraft:overworld";

	/** Số bảng độ cao lệch cỡ đã gặp từ lúc bật; chunk nạp ở nhiều luồng. */
	private static final AtomicInteger LECH_CO = new AtomicInteger();

	private TranCao() {}

	/** Có nên để game ghi dòng cảnh báo lệch cỡ này không: chỉ dòng đầu. Tổng số ghi lúc tắt server. */
	public static boolean ghiLechCo() {
		return LECH_CO.getAndIncrement() == 0;
	}

	/** Đỉnh của một vùng khai trong tệp: chạm trần gốc trở lên thì vùng không có nóc. */
	public static int dinhVung(int y) {
		return y >= GOC ? HET_TROI : y;
	}

	/** Đỉnh ghi vào tệp vùng: trần thật của thế giới, không thấp hơn trần gốc. */
	public static int dinhGhi(MinecraftServer s) {
		var w = s == null ? null : s.getLevel(Level.OVERWORLD);
		return w == null ? GOC : Math.max(GOC, w.getMaxY());
	}

	static void dangKy() {
		// lúc này chưa chiều nào được dựng, chưa chunk nào được đọc
		ServerLifecycleEvents.SERVER_STARTING.register(s -> {
			DimensionType t = s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.LEVEL_STEM).getValueOrThrow(LevelStem.OVERWORLD).type().value();
			soat(s.getWorldPath(LevelResource.ROOT).resolve(TEP), t.minY(), t.minY() + t.height() - 1);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			int n = LECH_CO.getAndSet(0);
			if (n > 0) LOG.info("[TranCao] {} bang do cao cua chunk cu da duoc tinh lai theo tran moi", n);
		});
	}

	/** Thư mục datapack còn nguyên mà trần vẫn thấp: gói đã bị lệnh /datapack disable tắt, chép lại không có tác dụng. */
	private static boolean biTat(Path tep) {
		return Files.isDirectory(tep.toAbsolutePath().getParent().getParent().resolve("datapacks/trancao"));
	}

	private static final String TAT_VI = "Datapack trancao van con trong world/datapacks nhung khong duoc nap: co le da bi tat bang lenh /datapack disable. Khoi phuc ban luu truoc luc tat,"
		+ " hoac go \"file/trancao\" khoi DataPacks.Disabled trong level.dat roi mo lai.";
	private static final String TAT_EN = "The trancao datapack is still in world/datapacks but was not loaded, most likely turned off with /datapack disable. Restore a backup from before that,"
		+ " or remove \"file/trancao\" from DataPacks.Disabled in level.dat and reopen,";

	/** Trần đang mở thấp hơn trần đã nhớ (hoặc đáy cao hơn) thì ném lỗi; cao hơn thì nhớ lại. Tệp hỏng mà trần đang là trần gốc cũng ném lỗi: rất có thể vừa mất datapack. */
	static void soat(Path tep, int day, int dinh) {
		int dayCu = day, dinhCu = dinh;
		boolean co = false;
		try {
			if (Files.exists(tep)) {
				JsonObject o = JsonParser.parseString(Files.readString(tep)).getAsJsonObject().getAsJsonObject(KHOA);
				dayCu = o.get("day").getAsInt();
				dinhCu = o.get("dinh").getAsInt();
				co = true;
			}
		} catch (Exception e) {
			if (dinh <= GOC) throw new IllegalStateException("Khong doc duoc " + tep + " nen khong biet the gioi nay tung mo voi tran nao, ma tran dang la y " + dinh
				+ ". Dat lai datapack tran cao, hoac xoa tep neu the gioi chua tung nang tran. | Cannot read the file above, so the previous build height is unknown."
				+ " Put the build height datapack back, or delete the file if this world was never raised.", e);
			LOG.error("[TranCao] khong doc duoc {}, ghi lai theo tran dang mo: {}", tep, e.toString());
		}
		if (dinh < dinhCu || day > dayCu)
			throw new IllegalStateException("The gioi nay tung mo voi do cao y " + dayCu + ".." + dinhCu + ", lan nay chi con y " + day + ".." + dinh
				+ ". Mo tiep la MAT moi khoi nam ngoai. " + (biTat(tep) ? TAT_VI : "Hay dat lai datapack tran cao vao world/datapacks.") + " Neu chap nhan mat, xoa tep " + tep
				+ " | This world was last opened with build height y " + dayCu + ".." + dinhCu + ". Opening it now would DELETE every block outside y " + day + ".." + dinh
				+ ". " + (biTat(tep) ? TAT_EN : "Put the build height datapack back,") + " or delete the file above to accept the loss.");
		if (!co && dinh == GOC && day == -64) return; // trần gốc thì không cần nhớ
		if (co && dinh == dinhCu && day == dayCu) {
			LOG.info("[TranCao] do cao the gioi: y {}..{}, khop tep nho", day, dinh); // phat_hanh.sh kiem đọc dòng này
			return;
		}
		JsonObject o = new JsonObject(), d = new JsonObject();
		d.addProperty("day", day);
		d.addProperty("dinh", dinh);
		o.add(KHOA, d);
		try {
			Files.createDirectories(tep.getParent());
			Path tam = tep.resolveSibling(tep.getFileName() + ".tam");
			Files.writeString(tam, o.toString());
			Files.move(tam, tep, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			LOG.info("[TranCao] do cao the gioi: y {}..{}, da nho", day, dinh);
		} catch (java.io.IOException e) {
			// chưa ai xây gì trên trần cũ, dừng lúc này không mất gì; mở tiếp mà không nhớ thì lần sau không còn chốt
			throw new IllegalStateException("Khong ghi duoc " + tep + ", khong nho duoc tran moi nen khong mo the gioi (dia day?) | Cannot write the file above, so the world was not opened.", e);
		}
	}
}
