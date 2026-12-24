package duongham;

import duongham.mixin.ClientLoginAccessor;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.networking.v1.ClientLoginNetworking;
import net.fabricmc.fabric.api.networking.v1.FriendlyByteBufs;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;

/**
 * Khoá riêng của máy này cho tên quản trị: lúc đăng nhập, server example.com gửi thử thách, máy ký bằng Ed25519. Khoá nằm ở ~/.dq-minecraft/khoa.txt
 * (dòng 1 khoá riêng, dòng 2 khoá công khai), khoá riêng không bao giờ in ra hay gửi đi. Server khác hỏi thì trả "không hiểu", để không ai nhờ
 * máy này ký hộ.
 */
final class KhoaTen {
	private static final Identifier KENH = Identifier.fromNamespaceAndPath("dq", "khoa");

	private KhoaTen() {}

	static void khoiDong() {
		ClientLoginNetworking.registerGlobalReceiver(KENH, (mc, may, hoi, xong) -> {
			ClientLoginAccessor noi = (ClientLoginAccessor) may;
			FriendlyByteBuf tra = null; // null = "không hiểu": server coi như máy không có khoá
			if (serverMinh(noi.duongham$connection().getRemoteAddress(), noi.duongham$serverData())) {
				try {
					String t = ky(mc.getUser().getName(), hoi.readByteArray(64));
					tra = FriendlyByteBufs.create();
					tra.writeUtf(t);
				} catch (IOException | GeneralSecurityException | RuntimeException e) {
					System.err.println("[duongham] khong ky duoc khoa ten quan tri: " + e.getClass().getSimpleName());
				}
			}
			return CompletableFuture.completedFuture(tra);
		});
	}

	/** Đang đi qua đường hầm của example.com, hoặc server thử trên chính máy này (gõ localhost). Xét đường nối thật, không tin tên server. */
	private static boolean serverMinh(SocketAddress xa, ServerData server) {
		if (Tunnel.quaHam(xa)) return true;
		if (server == null || !(xa instanceof InetSocketAddress i) || i.getAddress() == null || !i.getAddress().isLoopbackAddress()) return false;
		String ten = server.ip.toLowerCase(Locale.ROOT).split(":")[0];
		return ten.equals("localhost") || ten.equals("127.0.0.1");
	}

	/** "khoá công khai chữ ký". Phần được ký phải giống hệt duLieuKy ở mod/src/quantri/KhoaTen.java. */
	private static synchronized String ky(String ten, byte[] thu) throws IOException, GeneralSecurityException {
		Path tep = Path.of(System.getProperty("user.home"), ".dq-minecraft", "khoa.txt");
		if (!Files.exists(tep)) tao(tep);
		List<String> dong = Files.readAllLines(tep, StandardCharsets.ISO_8859_1);
		Signature s = Signature.getInstance("Ed25519");
		byte[] cong;
		try {
			PrivateKey rieng = KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(dong.get(0).strip())));
			cong = Base64.getDecoder().decode(dong.get(1).strip());
			s.initSign(rieng);
		} catch (GeneralSecurityException | IllegalArgumentException | IndexOutOfBoundsException e) {
			// giữ bản hỏng, sinh khoá mới: server sẽ coi là máy khác và chỉ cách đổi máy ở trang quản trị
			System.err.println("[duongham] tep khoa hong, doi ten thanh khoa.txt.hong va tao khoa moi");
			Files.move(tep, tep.resolveSibling("khoa.txt.hong"), StandardCopyOption.REPLACE_EXISTING);
			tao(tep);
			return ky(ten, thu);
		}
		byte[] dau = ("dq-khoa-ten-1\n" + ten.toLowerCase(Locale.ROOT) + "\n").getBytes(StandardCharsets.UTF_8);
		byte[] du = Arrays.copyOf(dau, dau.length + thu.length);
		System.arraycopy(thu, 0, du, dau.length, thu.length);
		s.update(du);
		return Base64.getEncoder().encodeToString(cong) + " " + Base64.getEncoder().encodeToString(s.sign());
	}

	private static void tao(Path tep) throws IOException, GeneralSecurityException {
		KeyPair k = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
		Files.createDirectories(tep.getParent());
		Path tam = tep.resolveSibling("khoa.txt.tam");
		Base64.Encoder b = Base64.getEncoder();
		Files.writeString(tam, b.encodeToString(k.getPrivate().getEncoded()) + "\n" + b.encodeToString(k.getPublic().getEncoded()) + "\n");
		Files.move(tam, tep, StandardCopyOption.REPLACE_EXISTING);
	}
}
