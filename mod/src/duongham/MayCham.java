package duongham;

import java.util.Arrays;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/**
 * Máy chạy dưới 30 khung hình mỗi giây thì nhắc một dòng cách làm nhẹ, chỉ hiện ở máy đó, không gửi đi đâu. Mỗi cách nhắc một lần mỗi lần mở game;
 * tắt hẳn: "nhacMayCham": false trong config/duongham.json.
 */
final class MayCham {
	static final int CHAM = 30, SO_MAU = 60;
	/** Mới vào hoặc vừa nhắc: đợi nạp đất, đợi người chơi chỉnh xong mới đo. */
	private static final int CHO = 90;
	/** Không xoay, không đi quá chừng này giây thì coi như treo máy: Dynamic FPS tự hạ khung hình, đo là sai. */
	private static final int TREO = 20;

	private static final int[] mau = new int[SO_MAU];
	private static int co, cho = CHO, yen;
	private static long luc;
	private static boolean nhacShader, nhacGame;
	private static Vec3 oCu = Vec3.ZERO;
	private static float xoayCu;

	private MayCham() {}

	static void quen() {
		co = 0;
		cho = CHO;
	}

	static void tick(Minecraft mc) {
		long nay = System.nanoTime();
		if (nay - luc < 1_000_000_000L) return;
		luc = nay;
		if (!CauHinh.nhacMayCham || nhacGame || !ServerNha.dangVao()) return;
		float xoay = mc.player.getYRot() + mc.player.getXRot();
		yen = xoay == xoayCu && mc.player.position().equals(oCu) ? yen + 1 : 0;
		xoayCu = xoay;
		oCu = mc.player.position();
		if (!mc.isWindowActive() || mc.gui.screen() != null || mc.gui.overlay() != null || yen > TREO || mc.options.framerateLimit().get() <= CHAM) return;
		if (cho > 0) {
			cho--;
			return;
		}
		mau[co++] = mc.getFps();
		if (co < SO_MAU) return;
		quen();
		boolean shader = shader();
		if (shader && nhacShader) return; // đã nhắc mà vẫn để shader là ý của người chơi
		String cau = cau(mau, shader, mc.options.getEffectiveRenderDistance());
		if (cau == null) return;
		if (shader) nhacShader = true;
		else nhacGame = true;
		System.out.println("[duongham] may cham: " + cau);
		mc.player.sendSystemMessage(Component.literal(cau).withStyle(s -> s.withColor(ChatFormatting.YELLOW).withInsertion("qt:hien")));
	}

	/** Câu nhắc, hoặc null nếu máy đủ nhanh. Lấy trung vị để vài giây khựng lúc nạp đất không tính. */
	static String cau(int[] fps, boolean shader, int tam) {
		int[] x = fps.clone();
		Arrays.sort(x);
		int giua = x[x.length / 2];
		if (giua >= CHAM) return null;
		String dau = "Máy bạn đang chạy khoảng " + giua + " khung hình mỗi giây. ";
		if (shader) return dau + "Bấm K để tắt shader cho nhẹ, bấm K lần nữa là bật lại.";
		return dau + "Cho nhẹ hơn: Options > Video Settings, " + (tam > 6 ? "Render Distance để 6, " : "") + "Particles để Minimal.";
	}

	private static boolean shader() {
		if (!FabricLoader.getInstance().isModLoaded("iris")) return false;
		try {
			Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			return (boolean) api.getMethod("isShaderPackInUse").invoke(api.getMethod("getInstance").invoke(null));
		} catch (ReflectiveOperationException | RuntimeException e) {
			return false;
		}
	}
}
