package dqchung;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Một luồng ghi đĩa riêng, để luồng game không phải chờ. */
public final class Dia {
	private static ScheduledExecutorService luong;

	private Dia() {}

	static synchronized void mo() {
		if (luong != null) return;
		luong = Executors.newSingleThreadScheduledExecutor(r -> {
			Thread t = new Thread(r, "dqchung-dia");
			t.setDaemon(true);
			return t;
		});
		luong.scheduleWithFixedDelay(SoDo::xa, 60, 60, TimeUnit.SECONDS);
	}

	/** Chạy trên luồng đĩa, theo đúng thứ tự gọi. */
	static synchronized void sau(Runnable r) {
		if (luong == null) r.run();
		else luong.execute(r);
	}

	/** Ghi tệp tạm rồi đổi tên, sập giữa chừng vẫn còn bản cũ. */
	public static void viet(Path tep, String noiDung) {
		sau(() -> {
			try {
				Files.createDirectories(tep.getParent());
				Path tam = tep.resolveSibling(tep.getFileName() + ".tmp");
				Files.writeString(tam, noiDung);
				Files.move(tam, tep, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (IOException e) {
				DqChung.LOG.error("[Dia] khong ghi duoc {}", tep, e);
			}
		});
	}

	/** Nối vào cuối tệp. Lần trước sập giữa dòng thì xuống dòng trước, để dòng mới không dính vào dòng cụt. */
	static void noi(Path tep, String dong) throws IOException {
		Files.createDirectories(tep.getParent());
		try (RandomAccessFile f = new RandomAccessFile(tep.toFile(), "rw")) {
			long n = f.length();
			if (n > 0) {
				f.seek(n - 1);
				if (f.read() != '\n') f.write('\n');
			}
			f.seek(f.length());
			f.write(dong.getBytes(StandardCharsets.UTF_8));
		}
	}

	/** Ghi nốt mọi thứ rồi dừng luồng; chỉ gọi lúc server đã dừng. */
	static synchronized void dong() {
		if (luong == null) return;
		luong.execute(SoDo::xa);
		luong.shutdown();
		try {
			if (!luong.awaitTermination(10, TimeUnit.SECONDS)) DqChung.LOG.error("[Dia] ghi chua xong sau 10 giay");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		luong = null;
	}
}
