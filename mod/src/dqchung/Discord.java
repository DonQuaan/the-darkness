package dqchung;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Gửi một tin lên kênh Discord qua webhook ở biến môi trường DISCORD_WEBHOOK. Không bao giờ ghi địa chỉ webhook ra log. */
public final class Discord {
	private static final String WEBHOOK = System.getenv("DISCORD_WEBHOOK");

	private Discord() {}

	/** Có gửi được không: công tắc "discord" bật và đã có webhook. */
	public static boolean san() {
		return CongTac.bat("discord") && hopLe(WEBHOOK);
	}

	/** Gửi ở luồng ảo; thiếu webhook hoặc tắt công tắc "discord" thì im lặng bỏ qua. */
	public static void gui(String tin) {
		if (!san() || tin == null || tin.isBlank()) return;
		Thread.ofVirtual().name("dqchung-discord").start(() -> {
			try (HttpClient c = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()) {
				var yc = HttpRequest.newBuilder(URI.create(WEBHOOK.trim())).timeout(Duration.ofSeconds(10))
					.header("content-type", "application/json").POST(HttpRequest.BodyPublishers.ofString(than(tin))).build();
				int ma = c.send(yc, HttpResponse.BodyHandlers.discarding()).statusCode();
				if (ma >= 300) DqChung.LOG.warn("[Discord] bi tu choi, ma {}", ma);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			} catch (Exception e) {
				DqChung.LOG.warn("[Discord] khong gui duoc: {}", e.getClass().getSimpleName());
			}
		});
	}

	static boolean hopLe(String url) {
		return url != null && (url.startsWith("https://discord.com/api/webhooks/") || url.startsWith("https://discordapp.com/api/webhooks/"));
	}

	/** Không cho tin nào gọi tên ai (@everyone, @người). Discord nhận tối đa 2000 ký tự. */
	static String than(String tin) {
		JsonObject o = new JsonObject();
		o.addProperty("content", tin.length() > 2000 ? tin.substring(0, 2000) : tin);
		JsonObject goi = new JsonObject();
		goi.add("parse", new JsonArray());
		o.add("allowed_mentions", goi);
		return o.toString();
	}
}
