package dqchung;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.fabricmc.fabric.api.networking.v1.context.PacketContextProvider;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundRecipeBookAddPacket;
import net.minecraft.network.protocol.game.ClientboundRecipeBookSettingsPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.RecipeBookSettings;
import net.minecraft.stats.ServerRecipeBook;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Công tắc "congthuc": ai vào server cũng biết sẵn mọi công thức. Tắt thì không trao thêm, cái đã trao giữ nguyên.
 * Không dùng awardRecipes: đường đó gửi gói "thêm mới", client hiện thông báo cho từng công thức. Ở đây ghi thẳng vào sổ;
 * người đang vào được ghi trước khi game gửi sổ lần đầu, người đang online được gửi lại cả sổ (gói thay thế, không thông báo).
 * Game gửi cả sổ trong một gói, không chia được, nên có chốt: gói thử quá lớn hoặc mã hoá lỗi thì phiên này không trao gì.
 */
final class CongThuc {
	private static final int TOI_DA_CONG_THUC = 20_000;
	static final int TOI_DA_BYTE = 2_000_000;
	/** Công tắc ở nhịp trước, để biết lúc vừa được bật. */
	private static boolean dangBat;
	/** Đóng cho tới khi gói thử của bộ công thức hiện tại đạt. */
	private static boolean anToan;

	/** Cỡ các gói gửi cho một người đã biết mọi công thức. */
	record Goi(int muc, int byteThem, int byteCaiDat) {}

	private CongThuc() {}

	static void dangKy() {
		// INIT chạy lúc dựng kết nối chơi: dữ liệu người chơi đã nạp, game chưa gửi sổ công thức.
		ServerPlayConnectionEvents.INIT.register((ketNoi, s) -> vao(ketNoi.player));
		ServerLifecycleEvents.SERVER_STARTED.register(CongThuc::soat);
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((s, tai, duoc) -> {
			if (!duoc) return;
			soat(s);
			traoHet(s);
		});
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			boolean bat = CongTac.bat("congthuc");
			if (bat && !dangBat) traoHet(s);
			dangBat = bat;
		});
	}

	static boolean anToan() {
		return anToan;
	}

	/**
	 * Dựng và mã hoá đúng hai gói mà ServerRecipeBook.sendInitialRecipeBook gửi. Game mã hoá gói trong ngữ cảnh của một kết nối,
	 * và có mod đổi cách mã hoá nguyên liệu dựa vào ngữ cảnh đó, nên gói thử mượn ngữ cảnh của một kết nối trống.
	 */
	static Goi doGoi(MinecraftServer s) {
		try {
			return NguCanh.ma(s);
		} catch (LinkageError e) {
			return maHoa(s); // Fabric API cũ chưa có ngữ cảnh gói
		}
	}

	/** Tách riêng để lớp ngoài không phụ thuộc API ngữ cảnh gói. */
	private static final class NguCanh {
		static Goi ma(MinecraftServer s) {
			Object ketNoi = new Connection(PacketFlow.SERVERBOUND);
			PacketContext nguCanh = ((PacketContextProvider) ketNoi).getPacketContext();
			// kết nối thật được điền hai mục này lúc đăng nhập; kết nối trống thì tự điền
			dat(nguCanh, PacketContext.SERVER_INSTANCE, s);
			dat(nguCanh, PacketContext.REGISTRY_ACCESS, s.registryAccess());
			return PacketContext.supplyWithContext((PacketContextProvider) ketNoi, () -> maHoa(s));
		}

		private static <T> void dat(PacketContext nguCanh, PacketContext.ReadKey<T> khoa, T giaTri) {
			if (khoa instanceof PacketContext.Key<T> ghiDuoc) nguCanh.set(ghiDuoc, giaTri);
		}
	}

	private static Goi maHoa(MinecraftServer s) {
		List<ClientboundRecipeBookAddPacket.Entry> muc = new ArrayList<>();
		var bo = s.getRecipeManager();
		for (RecipeHolder<?> ct : bo.getRecipes())
			bo.listDisplaysForRecipe(ct.id(), d -> muc.add(new ClientboundRecipeBookAddPacket.Entry(d, false, false)));
		var them = new RegistryFriendlyByteBuf(Unpooled.buffer(), s.registryAccess());
		var caiDat = new RegistryFriendlyByteBuf(Unpooled.buffer(), s.registryAccess());
		try {
			ClientboundRecipeBookAddPacket.STREAM_CODEC.encode(them, new ClientboundRecipeBookAddPacket(muc, true));
			ClientboundRecipeBookSettingsPacket.STREAM_CODEC.encode(caiDat, new ClientboundRecipeBookSettingsPacket(new RecipeBookSettings()));
			return new Goi(muc.size(), them.readableBytes(), caiDat.readableBytes());
		} finally {
			them.release();
			caiDat.release();
		}
	}

	private static void soat(MinecraftServer s) {
		anToan = false;
		int so = s.getRecipeManager().getRecipes().size();
		if (so > TOI_DA_CONG_THUC) {
			DqChung.LOG.warn("[CongThuc] TU TAT phien nay: {} cong thuc, qua nguong {}", so, TOI_DA_CONG_THUC);
			return;
		}
		long dau = System.nanoTime();
		Goi g;
		try {
			g = doGoi(s);
		} catch (RuntimeException | LinkageError e) {
			DqChung.LOG.warn("[CongThuc] TU TAT phien nay: ma hoa goi so cong thuc bi loi", e);
			return;
		}
		long ms = (System.nanoTime() - dau) / 1_000_000;
		anToan = g.byteThem() <= TOI_DA_BYTE;
		if (anToan) DqChung.LOG.info("[CongThuc] {} cong thuc, {} muc, goi {} byte, do trong {} ms", so, g.muc(), g.byteThem(), ms);
		else DqChung.LOG.warn("[CongThuc] TU TAT phien nay: goi so cong thuc {} byte, qua {} (do trong {} ms)", g.byteThem(), TOI_DA_BYTE, ms);
	}

	static void vao(ServerPlayer p) {
		if (anToan && CongTac.bat("congthuc")) ghi(p);
	}

	private static void traoHet(MinecraftServer s) {
		if (!anToan || !CongTac.bat("congthuc")) return;
		for (ServerPlayer p : s.getPlayerList().getPlayers()) trao(p);
	}

	/** Trả về số công thức mới ghi vào sổ; bằng 0 thì không gửi gói nào. */
	static int trao(ServerPlayer p) {
		int moi = ghi(p);
		if (moi > 0) p.getRecipeBook().sendInitialRecipeBook(p);
		return moi;
	}

	private static int ghi(ServerPlayer p) {
		ServerRecipeBook so = p.getRecipeBook();
		int moi = 0;
		for (RecipeHolder<?> ct : p.level().getServer().getRecipeManager().getRecipes()) {
			if (so.contains(ct.id())) continue;
			so.add(ct.id());
			moi++;
		}
		return moi;
	}
}
