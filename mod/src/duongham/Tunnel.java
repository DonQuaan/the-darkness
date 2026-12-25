package duongham;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

/** Cổng cục bộ: mỗi kết nối của Minecraft được chuyển nguyên byte qua một WebSocket tới Cloudflare. */
public final class Tunnel {
	public static final String HOST = "example.com";
	private static final URI REMOTE = URI.create(System.getProperty("duongham.url", "wss://your-game-worker.your-subdomain.workers.dev.invalid/play"));
	private static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(10)).build();
	private static ServerSocket listener;
	private static boolean chayRieng;

	private Tunnel() {}

	/** Mở cổng ở lần dùng đầu tiên; chỉ nghe trên chính máy này. */
	public static synchronized Optional<InetSocketAddress> localAddress() {
		try {
			if (listener == null || listener.isClosed()) {
				listener = new ServerSocket(Integer.getInteger("duongham.port", 0), 16, InetAddress.getLoopbackAddress());
				ServerSocket s = listener;
				Thread.ofPlatform().daemon().name("duongham").start(() -> accept(s));
			}
			return Optional.of(new InetSocketAddress(InetAddress.getLoopbackAddress(), listener.getLocalPort()));
		} catch (IOException e) {
			return Optional.empty();
		}
	}

	/** true: kết nối này đi qua cổng của đường hầm, tức là đang tới đúng server của mình. */
	static synchronized boolean quaHam(SocketAddress xa) {
		return listener != null && xa instanceof InetSocketAddress i && i.getAddress() != null && i.getAddress().isLoopbackAddress() && i.getPort() == listener.getLocalPort();
	}

	private static void accept(ServerSocket s) {
		while (!s.isClosed()) {
			try {
				Socket c = s.accept();
				Thread.ofVirtual().start(() -> relay(c));
			} catch (IOException e) {
				return;
			}
		}
	}

	private static void relay(Socket c) {
		WebSocket ws = null;
		try (c) {
			c.setTcpNoDelay(true);
			ws = HTTP.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(10)).buildAsync(URI.create(REMOTE + "?goi=" + (chayRieng ? "du" : KiemMod.ma())), new Down(c)).get(15, TimeUnit.SECONDS);
			InputStream in = c.getInputStream();
			byte[] buf = new byte[32 * 1024];
			for (int n; (n = in.read(buf)) >= 0; ) {
				ws.sendBinary(ByteBuffer.wrap(buf, 0, n), true).get(30, TimeUnit.SECONDS);
			}
			ws.sendClose(WebSocket.NORMAL_CLOSURE, "").get(5, TimeUnit.SECONDS);
		} catch (Exception e) {
			if (ws != null) ws.abort();
		}
	}

	/** Chiều server -> người chơi. */
	private static final class Down implements WebSocket.Listener {
		private final Socket socket;

		Down(Socket socket) {
			this.socket = socket;
		}

		@Override
		public CompletionStage<?> onBinary(WebSocket ws, ByteBuffer data, boolean last) {
			try {
				byte[] b = new byte[data.remaining()];
				data.get(b);
				OutputStream out = socket.getOutputStream();
				out.write(b);
				ws.request(1);
			} catch (IOException e) {
				ws.abort();
			}
			return null;
		}

		@Override
		public CompletionStage<?> onClose(WebSocket ws, int code, String reason) {
			close();
			return null;
		}

		@Override
		public void onError(WebSocket ws, Throwable error) {
			close();
		}

		private void close() {
			try {
				socket.close();
			} catch (IOException ignored) {
				// đã đóng
			}
		}
	}

	/** Chạy riêng để đo thử: java -Dduongham.port=25599 -cp duongham.jar duongham.Tunnel */
	public static void main(String[] a) throws InterruptedException {
		chayRieng = true;
		System.out.println(localAddress());
		Thread.currentThread().join();
	}
}
