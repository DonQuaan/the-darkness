package dqquai;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/** Ngày thứ mấy kể từ mốc của /dokho (mod quantri): đọc lại tệp mỗi phút để theo kịp khi admin đặt lại mốc. */
final class Ngay {
	private static long moc = Long.MIN_VALUE;
	private static int ngay = 1;

	private Ngay() {}

	/** 1 = ngày đầu tiên. */
	static int nay() {
		return ngay;
	}

	/** Mốc ngày của /dokho, để bộ tự kiểm chạy đúng cả trên thế giới có mốc khác 0. */
	static long moc() {
		return moc;
	}

	/** Chỉ cho bộ tự kiểm; giây sau tinh() tính lại. */
	static void ep(int n) {
		ngay = n;
	}

	private static long homNay(MinecraftServer s) {
		return Math.floorDiv(s.overworld().getOverworldClockTime(), 24000L);
	}

	static void doc(MinecraftServer s) {
		Path f = s.getWorldPath(LevelResource.ROOT).resolve("quantri/dokho.json");
		try {
			moc = Files.exists(f) ? JsonParser.parseString(Files.readString(f)).getAsJsonObject().get("moc").getAsLong() : homNay(s);
		} catch (Exception e) {
			if (moc == Long.MIN_VALUE) moc = homNay(s); // tệp đang ghi dở hoặc hỏng: giữ mốc cũ
			DqQuai.LOG.warn("[Ngay] khong doc duoc {}: {}", f, e.toString());
		}
		tinh(s);
	}

	static void tinh(MinecraftServer s) {
		ngay = (int) Math.clamp(homNay(s) - moc + 1, 1, 100000);
	}
}
