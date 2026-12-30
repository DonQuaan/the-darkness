package dq2nen;

import chung.Kiem;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.commands.CommandSourceStack;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Configurator;
import org.apache.logging.log4j.core.config.Property;

/** Khung bài thử trong game: nhắc khi log im, luôn có đúng một dòng tổng, luôn dọn; và không mã nào gắn tai nghe vào logger có tên. */
public class ThuNen6 {
	private static final Queue<String> LOG = new ConcurrentLinkedQueue<>();

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Configurator.setRootLevel(Level.INFO);
		var nghe = new AbstractAppender("thu-nen-6", null, null, true, Property.EMPTY_ARRAY) {
			@Override
			public void append(LogEvent e) {
				LOG.add(e.getMessage().getFormattedMessage());
			}
		};
		nghe.start();
		((Logger) LogManager.getRootLogger()).addAppender(nghe);
		nhac();
		loiThoat();
		nguoiChet();
		lenh();
		khongGanVaoLoggerCoTen();
		Kiem.xong();
	}

	private static BaiThu2.Bai mo(String... ten) {
		LOG.clear();
		BaiThu2.moLuot();
		for (String t : ten) BaiThu2.HANG.add(new BaiThu2.Bai(null, t));
		return BaiThu2.HANG.peek();
	}

	private static List<String> dong(String dau) {
		return LOG.stream().filter(x -> x.startsWith(dau)).toList();
	}

	private static void chay(int tick) {
		for (int i = 0; i < tick && !BaiThu2.HANG.isEmpty(); i++) BaiThu2.nhip(System.nanoTime());
	}

	private static void nhac() {
		var b = mo("x");
		b.lam(() -> b.kiem("y", true, ""));
		b.lam(() -> b.kiem("z", false, ""));
		b.doi("cua mo", 100, () -> false);
		chay(7);
		Kiem.dung("log vua co dong thi khong nhac", dong("[Thu] dang chay").isEmpty(), LOG);
		BaiThu2.nhip(System.nanoTime() + BaiThu2.IM);
		Kiem.dung("im du muoi giay thi nhac dung mot dong, dung dang chu", dong("[Thu] dang chay").equals(List.of("[Thu] dang chay x: buoc 3 cua mo (6/100), da 8 tick, 1/1 toi gio")), dong("[Thu] dang chay"));
		BaiThu2.nhip(System.nanoTime() + BaiThu2.IM / 2); // chính dòng nhắc cũng tính là có tiếng
		Kiem.dung("vua nhac xong thi thoi", dong("[Thu] dang chay").size() == 1, dong("[Thu] dang chay").size());
		// bộ chạy máy thử đếm phép kiểm bằng chữ DAT, HONG và coi bài đã xong khi thấy TONG, XONG
		Kiem.dung("dong nhac khong lam bo chay dem nham", dong("[Thu] dang chay").stream().noneMatch(x -> x.matches(".*\\b(DAT|HONG)\\b.*|.*(TONG|XONG|BO QUA).*")), "");
		chay(200);

		var c = mo("y");
		c.doi("cho", 1000, () -> false);
		chay(1);
		long truoc = System.nanoTime();
		LogManager.getLogger("dq2").info("[Thu] dong rieng cua bai");
		BaiThu2.nhip(truoc + BaiThu2.IM);
		Kiem.dung("dong bai tu in cung tinh la co tieng", dong("[Thu] dang chay").isEmpty(), LOG);
		LogManager.getLogger("dq2").info("dong khac cua mod");
		BaiThu2.nhip(System.nanoTime() + BaiThu2.IM);
		Kiem.dung("dong khong phai [Thu] thi khong tinh", dong("[Thu] dang chay").size() == 1, LOG);
		BaiThu2.dungGiuaChung();
	}

	private static void loiThoat() {
		int[] don = {0};
		record Ca(String ten, BaiThu2.Viec viec, int tick, String tong) {}
		var hang = List.of(
			new Ca("xong", () -> {}, 5, "[Thu] TONG: 0 dat, 0 hong"),
			new Ca("nem ngoai le", () -> { throw new IOException("thu"); }, 5, "[Thu] TONG: 0 dat, 1 hong"),
			new Ca("nem AssertionError", () -> { throw new AssertionError("thu"); }, 5, "[Thu] TONG: 0 dat, 1 hong"),
			new Ca("nem StackOverflowError", () -> { throw new StackOverflowError(); }, 5, "[Thu] TONG: 0 dat, 1 hong"));
		for (Ca c : hang) {
			var b = mo(c.ten);
			don[0] = 0;
			b.don(() -> { throw new AssertionError("don hong"); });
			b.don(() -> b.don(() -> don[0]++)); // dọn đăng ký thêm việc dọn
			b.don(() -> don[0]++);
			b.lam(c.viec);
			chay(c.tick);
			Kiem.dung(c.ten + ": mot dong tong, don du", dong("[Thu] TONG").equals(List.of(c.tong)) && don[0] == 2 && BaiThu2.HANG.isEmpty(), dong("[Thu] TONG") + ", don " + don[0]);
		}

		var q = mo("han");
		don[0] = 0;
		q.don(() -> don[0]++);
		q.doi("khong bao gio", 3, () -> false);
		q.lam(() -> don[0] += 100);
		chay(10);
		Kiem.dung("qua han: mot dong tong, don du, bo buoc sau", dong("[Thu] TONG").equals(List.of("[Thu] TONG: 0 dat, 1 hong")) && don[0] == 1, dong("[Thu]"));

		var h = mo("mot", "hai");
		don[0] = 0;
		h.lam(() -> h.kiem("y", true, ""));
		chay(10);
		Kiem.dung("nhieu bai: mot dong tong o cuoi luot", dong("[Thu] TONG").equals(List.of("[Thu] TONG: 1 dat, 0 hong")), dong("[Thu] TONG"));

		var d = mo("dung", "ke tiep");
		d.don(() -> don[0]++);
		d.doi("cho", 1000, () -> false);
		chay(4);
		BaiThu2.dungGiuaChung();
		BaiThu2.dungGiuaChung();
		BaiThu2.nhip(System.nanoTime());
		Kiem.dung("server dung: mot dong tong, tinh la hong, don du", dong("[Thu] TONG").equals(List.of("[Thu] TONG: 0 dat, 1 hong")) && don[0] == 1 && BaiThu2.HANG.isEmpty(), dong("[Thu]"));
		Kiem.dung("server dung: noi ro bai nao chua chay", dong("[Thu] BO QUA").equals(List.of("[Thu] BO QUA vi server dung: [ke tiep]")), dong("[Thu] BO QUA"));

		LOG.clear();
		LogManager.getLogger("dq2").info("con nghe duoc");
		Kiem.dung("het luot thi dong cua mod van ra logger goc", LOG.contains("con nghe duoc"), LOG);
		Kiem.dung("logger dq2 khong bi dung cau hinh rieng", ((Logger) LogManager.getLogger("dq2")).getContext().getConfiguration().getLoggers().keySet().stream().noneMatch("dq2"::equals), "");
		Kiem.dung("tai nghe cua khung da go", !((Logger) LogManager.getRootLogger()).getAppenders().containsKey("dq2-khung-thu"), ((Logger) LogManager.getRootLogger()).getAppenders().keySet());
	}

	/** Người chết giữa bài: một dòng nói vì đòn gì, ba đòn gần nhất trước đó, bài đang ở đâu; không làm bộ chạy đếm nhầm. */
	private static void nguoiChet() {
		UUID u = new UUID(0, 7), khac = new UUID(0, 8);
		var b = mo("x");
		b.doi("doi san", 100, () -> false);
		chay(3);
		for (int i = 1; i <= 4; i++) BaiThu2.nhoDon(u, "don " + i);
		BaiThu2.baoChet(u, "ThuA", "minecraft:out_of_world", "o 0 -130 0");
		BaiThu2.baoChet(khac, "ThuB", "minecraft:fall", "o 1 2 3");
		Kiem.dung("chet: du nguon, cho, ba don gan nhat, buoc cua bai", dong("[Thu] GHI CHU ThuA").equals(List.of(
			"[Thu] GHI CHU ThuA chet vi minecraft:out_of_world, o 0 -130 0; don truoc do: don 2 | don 3 | don 4; bai x: buoc 1 doi san (3/100), da 3 tick, 0/0 toi gio")), dong("[Thu] GHI CHU"));
		Kiem.dung("chet ma chua trung don nao", dong("[Thu] GHI CHU ThuB").size() == 1 && dong("[Thu] GHI CHU ThuB").getFirst().contains("don truoc do: khong co"), dong("[Thu] GHI CHU"));
		Kiem.dung("dong bao chet khong lam bo chay dem nham", dong("[Thu] GHI CHU").stream().noneMatch(x -> x.matches(".*\\b(DAT|HONG)\\b.*|.*(TONG|XONG|BO QUA).*")), "");
		BaiThu2.dungGiuaChung();
		LOG.clear();
		BaiThu2.nhoDon(u, "ngoai bai");
		BaiThu2.baoChet(u, "ThuA", "minecraft:fall", "");
		Kiem.dung("khong co bai nao chay thi im", LOG.isEmpty(), LOG);
	}

	private static void lenh() throws Exception {
		var d = new CommandDispatcher<CommandSourceStack>();
		int[] cu = {0};
		d.register(LiteralArgumentBuilder.<CommandSourceStack>literal("dq20").then(LiteralArgumentBuilder.<CommandSourceStack>literal("tinhtrang").executes(c -> ++cu[0]))
			.then(LiteralArgumentBuilder.<CommandSourceStack>literal("thu").executes(c -> 7)));
		var truoc = d.findNode(List.of("dq20", "tinhtrang")).getCommand();
		BaiThu2.themTinhTrang(d);
		var sau = d.findNode(List.of("dq20", "tinhtrang")).getCommand();
		Kiem.dung("lenh tinhtrang duoc noi them, nhanh khac con nguyen", sau != truoc && d.findNode(List.of("dq20", "thu")).getCommand() != null, "");
		List<String> chu = new ArrayList<>();
		chu.add(BaiThu2.tinhTrang());
		var b = mo("a", "b", "c");
		b.doi("cua mo", 100, () -> false);
		chay(3);
		chu.add(BaiThu2.tinhTrang());
		BaiThu2.dungGiuaChung();
		Kiem.dung("khong co bai thi noi khong co", chu.get(0).startsWith("Bài thử: không bài nào đang chạy"), chu.get(0));
		Kiem.dung("dang chay thi co ten, buoc, tick, hang cho", chu.get(1).startsWith("Bài thử đang chạy: a: buoc 1 cua mo (3/100), da 3 tick, 0/0 toi gio") && chu.get(1).endsWith("Hàng chờ: [b, c]"), chu.get(1));
	}

	// ---------- soát mã nguồn ----------

	private static final Pattern GOI = Pattern.compile("([\\w.]+(?:\\(\\))?|\\((?:[^()]|\\([^()]*\\))*\\))\\s*\\.\\s*addAppender\\s*\\(|\\b(addLoggerAppender)\\s*\\(");

	/** Chuỗi, ký tự và chú thích, đọc một lượt từ trái sang: "a/*" trong một chuỗi không mở chú thích, "http://" cũng vậy. */
	private static final Pattern BO = Pattern.compile("\"\"\"[\\s\\S]*?\"\"\"|\"[^\"\\\\\n]*+(?:\\\\.[^\"\\\\\n]*+)*+\"|'(?:\\\\.|[^'\\\\\n])++'|//[^\n]*+|/\\*[\\s\\S]*?\\*/");

	/** Các lời gọi addAppender mà nơi nhận không chắc là logger gốc. Không theo được đường đi của biến thì coi là sai. */
	private static List<String> sai(String ma, int[] dem) {
		String s = BO.matcher(ma).replaceAll(m -> m.group().startsWith("/") ? " " : "0"); // nội dung chuỗi không cần: nơi nhận chỉ xét có phải getRootLogger() không
		List<String> ra = new ArrayList<>();
		Matcher m = GOI.matcher(s);
		while (m.find()) {
			dem[0]++;
			String noi = m.group(1);
			if (noi == null || !laGoc(noi, s.substring(0, m.start()), s)) ra.add(m.group().strip());
		}
		int tatCa = s.split("\\b(addAppender|addLoggerAppender)\\b", -1).length - 1, nhan = (int) GOI.matcher(s).results().count();
		if (tatCa != nhan) ra.add((tatCa - nhan) + " loi goi viet la, khong doc duoc noi nhan");
		return ra;
	}

	private static boolean laGoc(String noi, String truoc, String ca) {
		if (noi.contains("getRootLogger()")) return true;
		if (noi.matches("\\w+\\(\\)")) return Pattern.compile("\\b" + noi.replace("()", "\\(\\)") + "\\s*\\{\\s*return[^;]*getRootLogger\\(\\)\\s*;").matcher(ca).find();
		if (!noi.matches("\\w+")) return false;
		// lần gán hay khai báo gần nhất phía trên: "x = ...;" hoặc "... instanceof Logger x"
		String cuoi = null;
		Matcher g = Pattern.compile("\\b" + noi + "\\s*=(?!=)([^;]*);|([^;{}]*)\\binstanceof\\s+[\\w.]+\\s+" + noi + "\\b").matcher(truoc);
		while (g.find()) cuoi = g.group();
		return cuoi != null && cuoi.contains("getRootLogger()");
	}

	private static void khongGanVaoLoggerCoTen() throws IOException {
		int[] dem = {0};
		for (String xau : List.of(
			"((Logger) LogManager.getLogger(\"dq2\")).addAppender(log);",
			"var g = (Logger) LogManager.getLogger(\"dq2\"); g.addAppender(log);",
			"var g = LogManager.getRootLogger(); g = LogManager.getLogger(\"dq2\"); g.addAppender(log);",
			"if (LogManager.getLogger(\"dq2\") instanceof Logger g) g.addAppender(log);",
			"Logger goc() { return (Logger) LogManager.getLogger(\"dq2\"); } void gan() { goc().addAppender(this); }",
			"cauHinh.getLoggerConfig(\"dq2\").addAppender(log, null, null);",
			"cauHinh.addLoggerAppender(l, log);",
			"LOG.addAppender(log);",
			"Consumer<Appender> gan = LOG::addAppender;",
			"var o = \"mod/*.jar\"; LOG.addAppender(log); /* het */",
			"var o = \"a // b\"; LOG.addAppender(log);")) Kiem.dung("phep soat bat duoc: " + xau, !sai(xau, dem).isEmpty(), "");
		for (String tot : List.of(
			"((Logger) LogManager.getRootLogger()).addAppender(this);",
			"var goc = (Logger) LogManager.getRootLogger(); if (vao) { goc.addAppender(this); }",
			"if (LogManager.getRootLogger() instanceof org.apache.logging.log4j.core.Logger g) { log.start(); g.addAppender(log); }",
			"Logger goc() { return (Logger) LogManager.getRootLogger(); } void gan() { goc().addAppender(this); }",
			"if (!(LogManager.getRootLogger() instanceof Logger goc)) return; goc.addAppender(MOT);",
			"/* g.addAppender(x) */ // LOG.addAppender(x)")) Kiem.dung("phep soat cho qua: " + tot, sai(tot, dem).isEmpty(), sai(tot, dem));

		Path goc = Path.of(System.getProperty("dq2.res")).resolve("../../src").normalize();
		List<String> loi = new ArrayList<>();
		dem[0] = 0;
		int tep = 0;
		try (var ds = Files.walk(goc)) {
			for (Path f : ds.filter(x -> x.toString().endsWith(".java")).toList()) {
				tep++;
				for (String x : sai(Files.readString(f), dem)) loi.add(goc.relativize(f) + ": " + x);
			}
		}
		Kiem.dung("mod/src: moi addAppender deu gan vao logger goc", loi.isEmpty() && dem[0] > 0, tep + " tep, " + dem[0] + " loi goi, sai " + loi);
	}
}
