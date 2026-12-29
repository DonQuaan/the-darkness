package dqmay;

import java.util.UUID;
import net.blay09.mods.waystones.api.MutableWaystone;
import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.api.WaystoneTypes;
import net.blay09.mods.waystones.api.WaystoneVisibility;
import net.blay09.mods.waystones.api.WaystonesAPI;
import net.blay09.mods.waystones.core.WaystoneIndexManager;
import net.blay09.mods.waystones.core.WaystoneSyncManager;
import net.blay09.mods.waystones.store.SavedDataWaystonesStore;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** Cột dịch chuyển (mod Waystones) của mỗi máy: đặt máy thì có cột dùng chung, gỡ máy thì cột mất khỏi danh sách. */
final class Cot {
	private static final boolean CO = FabricLoader.getInstance().isModLoaded("waystones");

	private Cot() {}

	/** Hỏng cột thì máy vẫn dùng được: chỉ ghi log và hiện ở "loiCuoi". */
	static void dat(ServerLevel w, So.May m) {
		if (!CO || m.cot == null) return;
		try {
			m.cotId = Ws.dat(w, new BlockPos(m.cot[0], m.cot[1], m.cot[2]), Mau.tenHien(m.ten));
		} catch (RuntimeException | LinkageError e) {
			DqMay.LOG.error("[May] khong dat duoc cot dich chuyen cua {}", m.id, e);
			Viec.loiCuoi = m.id + ": khong dat duoc cot dich chuyen";
		}
	}

	/**
	 * Gọi trước khi trả nền cũ: lúc trả, khối bị thay không qua đường phá thường nên Waystones không tự xoá tên. Xoá cột của máy và
	 * mọi cột trong hộp không có ở nền cũ (người chơi đặt thêm), kẻo thành tên mồ côi.
	 */
	static void go(ServerLevel w, So.May m, Khoi nen) {
		if (!CO) return;
		try {
			Ws.go(w, m, nen);
		} catch (RuntimeException | LinkageError e) {
			DqMay.LOG.error("[May] khong xoa duoc cot dich chuyen cua {}", m.id, e);
		}
		m.cotId = null;
	}

	/** Dời máy: chỉ xoá cột của chính máy; cột người chơi tự đặt trong hộp cũ thì để nguyên. */
	static void goRieng(ServerLevel w, So.May m) {
		if (!CO || m.cotId == null) return;
		try {
			Ws.goRieng(w, m.cotId);
		} catch (RuntimeException | LinkageError e) {
			DqMay.LOG.error("[May] khong xoa duoc cot dich chuyen cua {}", m.id, e);
		}
		m.cotId = null;
	}

	/** Đặt lại tên cột theo tên máy: lúc máy cũ còn đó thì cột mới phải mang số 2 ở cuối. */
	static void doiTen(ServerLevel w, So.May m) {
		if (!CO || m.cotId == null) return;
		try {
			Ws.ten(w, m.cotId, Mau.tenHien(m.ten));
		} catch (RuntimeException | LinkageError e) {
			DqMay.LOG.error("[May] khong doi duoc ten cot dich chuyen cua {}", m.id, e);
		}
	}

	/** Lớp riêng để server không có Waystones không phải nạp lớp của mod đó. */
	private static final class Ws {
		static String dat(ServerLevel w, BlockPos p, String ten) {
			MinecraftServer s = w.getServer();
			UUID id = WaystonesAPI.placeWaystone(w, p, WaystoneTypes.ANDESITE).orElseThrow().getWaystoneUid();
			var kho = SavedDataWaystonesStore.get(s);
			Waystone c = kho.getWaystoneById(id).orElseThrow();
			String moi = ten;
			for (int i = 2; kho.findWaystoneByName(moi).isPresent(); i++) moi = ten + " " + i;
			WaystoneVisibility cu = c.getVisibility();
			((MutableWaystone) c).setName(Component.literal(moi));
			((MutableWaystone) c).setVisibility(WaystoneVisibility.GLOBAL);
			kho.updateWaystone(c);
			WaystoneIndexManager.visibilityChanged(s, c, cu);
			WaystoneSyncManager.sendWaystoneUpdateToAll(s, c);
			return id.toString();
		}

		static void go(ServerLevel w, So.May m, Khoi nen) {
			MinecraftServer s = w.getServer();
			var bo = WaystonesAPI.getAllWaystones(s).stream().filter(c -> c.getWaystoneUid().toString().equals(m.cotId)
				|| c.getDimension() == w.dimension() && moiThem(m, nen, c.getPos())).toList();
			bo.forEach(c -> xoa(s, c));
		}

		static void goRieng(ServerLevel w, String id) {
			MinecraftServer s = w.getServer();
			WaystonesAPI.getAllWaystones(s).stream().filter(c -> c.getWaystoneUid().toString().equals(id)).toList().forEach(c -> xoa(s, c));
		}

		static void ten(ServerLevel w, String id, String ten) {
			MinecraftServer s = w.getServer();
			var kho = SavedDataWaystonesStore.get(s);
			Waystone c = kho.getWaystoneById(UUID.fromString(id)).orElseThrow();
			String moi = ten;
			for (int i = 2; kho.findWaystoneByName(moi).filter(k -> !k.getWaystoneUid().equals(c.getWaystoneUid())).isPresent(); i++) moi = ten + " " + i;
			((MutableWaystone) c).setName(Component.literal(moi));
			kho.updateWaystone(c);
			WaystoneSyncManager.sendWaystoneUpdateToAll(s, c);
		}

		private static void xoa(MinecraftServer s, Waystone c) {
			WaystonesAPI.removeWaystoneFromDatabase(s, c);
			WaystoneIndexManager.waystoneRemoved(c);
			WaystoneSyncManager.sendWaystoneRemovalToAll(s, c, true);
		}

		private static boolean moiThem(So.May m, Khoi nen, BlockPos p) {
			int x = p.getX() - m.x, y = p.getY() - m.y, z = p.getZ() - m.z;
			if (x < 0 || y < 0 || z < 0 || x >= nen.dx || y >= nen.dy || z >= nen.dz) return false;
			return !BuiltInRegistries.BLOCK.getKey(nen.o[(y * nen.dz + z) * nen.dx + x].getBlock()).getNamespace().equals("waystones");
		}
	}
}
