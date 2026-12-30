package dq2coche;

import dq2nen.*;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;

/** Chuỗi săn mồi: bốn bầy săn nhau theo vòng. Người chơi kéo bầy này lại gần bầy nó săn thì chúng quay sang cắn nhau. */
public final class CcChuoiSanMoi implements CoChe {
	private static final String[][] BAY = {{"zombie", "husk", "drowned", "zombie_villager"}, {"spider", "cave_spider", "silverfish"}, {"skeleton", "stray", "bogged"}, {"wolf", "polar_bear"}};
	private static final String[] TEN = {"Xác sống", "Nhện và bọ", "Bộ xương", "Thú hoang"};
	private static final String[] MON = {"minecraft:rotten_flesh", "minecraft:string", "minecraft:bone", "minecraft:leather"};

	@Override
	public void mo(KhungCoChe k) {
		double gan = k.so("gan", 10);
		int toiDa = k.nguyen("toi_da", 3), thuong = k.nguyen("thuong", 1), tran = k.nguyen("tran", 20);
		k.moiNguoi(40, p -> quet(k, p, gan, toiDa));
		k.haQuai((p, e, nguon) -> {
			Integer luc = k.<Map<UUID, Integer>>nho(p, "san", HashMap::new).remove(e.getUUID());
			if (luc == null || Nhip2.tick() - luc > 1200 || !CcXuongGiaCongTheoGio.laDich(e)) return;
			int so = k.tranGio(p, "tro", thuong, tran); // trần mỗi giờ chơi
			if (so > 0) k.nhanh(p, "Ngư ông đắc lợi: +" + NguyenLieu.roi(p, "tro_canh", so) + " " + NguyenLieu.ten("tro_canh"), ChatFormatting.AQUA);
		});
		k.trang(MON[2], (p, man) -> {
			for (int i = 0; i < BAY.length; i++) man.them(Khoi.muc(TEN[i] + " săn " + TEN[(i + 1) % BAY.length].toLowerCase()).mon(MON[i]));
			man.them(Khoi.dong("Để con đang đuổi bạn chạy tới cách bầy kia dưới " + (int) gan + " khối, chúng sẽ quay ra cắn nhau. Con có tên, thú đã thuần hay đang buộc dây thì đứng ngoài."));
			man.them(Khoi.dong("Tự tay hạ con vừa lao vào cuộc săn được " + thuong + " " + NguyenLieu.ten("tro_canh") + ", tối đa " + tran + " lần mỗi giờ chơi. Bạn đã châm ngòi " + HoSo.docSo(p, k.khoa("lan")) + " lần."));
		}, (p, nut) -> {});
	}

	private static void quet(KhungCoChe k, ServerPlayer p, double gan, int toiDa) {
		List<Mob> ds = p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16, 8, 16), CcChuoiSanMoi::duocSan);
		int n = Math.min(ds.size(), 24);
		int[] bay = new int[n];
		double[][] o = new double[n][];
		boolean[] duoi = new boolean[n];
		for (int i = 0; i < n; i++) {
			Mob m = ds.get(i);
			bay[i] = bay(loai(m));
			o[i] = new double[] {m.getX(), m.getY(), m.getZ()};
			duoi[i] = m.getTarget() == p;
		}
		for (int[] c : ghep(bay, o, duoi, gan, toiDa)) {
			Mob ke = ds.get(c[0]), moi = ds.get(c[1]);
			ke.setTarget(moi);
			moi.setTarget(ke); // cắn trả, để hai bầy cùng mất máu
			Map<UUID, Integer> san = k.nho(p, "san", HashMap::new);
			san.values().removeIf(t -> Nhip2.tick() - t > 1200);
			for (Mob m : List.of(ke, moi)) san.put(m.getUUID(), Nhip2.tick());
			HoSo.congSo(p, k.khoa("lan"), 1);
			k.nhanh(p, TEN[bay[c[0]]] + " quay sang săn " + TEN[bay[c[1]]].toLowerCase() + ". Lùi ra mà xem.", ChatFormatting.GOLD);
		}
	}

	private static String loai(Mob m) { return BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).getPath(); }
	private static boolean duocSan(Mob m) {
		if (!m.isAlive() || m.hasCustomName() || m.isLeashed() || m.isPassenger() || m.isVehicle()) return false;
		if (m instanceof OwnableEntity o && o.getOwnerReference() != null) return false;
		if (m instanceof ZombieVillager z && z.isConverting()) return false; // đang được người chơi chữa
		return duocKeo(m.entityTags()) && bay(loai(m)) >= 0;
	}

	// con của trận boss, raid cũ và mới ("dq2raid"), khu đấu hay máy farm thì không thuộc về thiên nhiên
	public static boolean tuDo(Set<String> the) { return the.stream().noneMatch(t -> t.startsWith("dqboss") || t.startsWith("dqraid") || t.startsWith("dq2raid") || t.startsWith("dqkhu") || t.startsWith("dqmay.")); }

	/** Được kéo vào cuộc săn: ngoài những con trên, còn chừa hồn thú, lính canh và con đang được hệ khác giữ ("dq2.giu"). */
	public static boolean duocKeo(Set<String> the) { return tuDo(the) && the.stream().noneMatch(t -> t.startsWith("dq2.giu")); }

	/** Số bầy của một loài (mã không có "minecraft:"), -1 khi loài đứng ngoài chuỗi. */
	public static int bay(String loai) {
		for (int i = 0; i < BAY.length; i++) if (Arrays.asList(BAY[i]).contains(loai)) return i;
		return -1;
	}

	public static boolean san(int ke, int moi) { return ke >= 0 && moi == (ke + 1) % BAY.length; }
	/** Các cặp {kẻ săn, con mồi} đủ gần và có một bên đang đuổi người chơi; mỗi con chỉ vào một cặp. */
	public static List<int[]> ghep(int[] bay, double[][] o, boolean[] duoi, double gan, int toiDa) {
		List<int[]> ra = new ArrayList<>();
		boolean[] dung = new boolean[bay.length];
		for (int i = 0; i < bay.length; i++) for (int j = 0; j < bay.length && ra.size() < toiDa && !dung[i]; j++) {
			if (dung[j] || !san(bay[i], bay[j]) || !(duoi[i] || duoi[j])) continue;
			double x = o[i][0] - o[j][0], y = o[i][1] - o[j][1], z = o[i][2] - o[j][2];
			if (x * x + y * y + z * z > gan * gan) continue;
			dung[i] = dung[j] = true;
			ra.add(new int[] {i, j});
		}
		return ra;
	}
}
