package dq2vukhi;

import chung.Kiem;
import java.util.ArrayList;
import java.util.List;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.slf4j.LoggerFactory;

/** Bài mon-3 nghe lỗi [Vai] bằng một appender: trong lúc nghe và sau khi gỡ, dòng của mod vẫn phải tới log server. Dùng đúng cấu hình log4j của game. */
public class ThuNgheLog {
	private static final class Goc extends AbstractAppender {
		final List<String> dong = new ArrayList<>();

		Goc() {
			super("thu-goc", null, null, true, Property.EMPTY_ARRAY);
		}

		@Override
		public void append(LogEvent e) {
			dong.add(e.getMessage().getFormattedMessage());
		}
	}

	public static void main(String[] a) {
		var mod = LoggerFactory.getLogger("dq2");
		Goc server = new Goc();
		server.start();
		((Logger) LogManager.getRootLogger()).addAppender(server);
		Thu2C.NgheLog nghe = new Thu2C.NgheLog();
		mod.info("truoc");
		nghe.gan();
		mod.info("[Thu] trong luc nghe");
		mod.error("[Vai] loi thu");
		mod.error("[Thu] HONG gi do");
		mod.warn("[Vai] chi la canh bao");
		LoggerFactory.getLogger("mod_khac").error("[Vai] cua mod khac");
		nghe.go();
		mod.error("[Vai] sau khi go");
		Kiem.dung("log server nhan du dong cua mod truoc, trong va sau luc nghe", server.dong.equals(List.of("truoc", "[Thu] trong luc nghe", "[Vai] loi thu",
			"[Thu] HONG gi do", "[Vai] chi la canh bao", "[Vai] cua mod khac", "[Vai] sau khi go")), server.dong);
		Kiem.dung("bai chi gom loi [Vai] cua mod 2.0 trong luc nghe", List.copyOf(nghe.loi).equals(List.of("[Vai] loi thu")), nghe.loi);

		NhacCho n = new NhacCho();
		long t = System.nanoTime() + NhacCho.CACH;
		Kiem.dung("chua du muoi giay thi chua nhac", !n.denLuot(System.nanoTime()), "");
		Kiem.dung("du muoi giay thi nhac, roi tinh lai tu dau", n.denLuot(t) && !n.denLuot(t + NhacCho.CACH - 1) && n.denLuot(t + NhacCho.CACH), "");
		Kiem.xong();
	}
}
