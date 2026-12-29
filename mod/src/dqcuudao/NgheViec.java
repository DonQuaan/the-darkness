package dqcuudao;

import dqchung.CongTac;
import dqchung.SuKien;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.Level;
import java.util.List;
import net.minecraft.world.level.block.Block;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quantri.Sach;

/** Các việc không có thống kê: đe, phù phép, nồi, đũa, nuôi, rương, quái chết, boss, raid. */
public final class NgheViec {
	private static final Logger LOG = LoggerFactory.getLogger("dqcuudao");
	/** Móc đã thật sự chạy vào ít nhất một lần; bài thử đọc. Có phương thức trong lớp đích chưa chứng tỏ đã cấy được. */
	static final Set<String> DA_CHAY = java.util.concurrent.ConcurrentHashMap.newKeySet();
	private static boolean duaHong;

	private NgheViec() {}

	public static void chay(String moc) {
		DA_CHAY.add(moc);
	}

	public static void datKhoi(ServerPlayer p, BlockPos o, Block b) {
		chay("dat");
		if (CongTac.bat("cuudao")) NgheStat.dat(p, o, b, "dat");
	}

	/** Pit-tông sắp đẩy các khối trong bi theo hướng huong. */
	public static void pitTong(Level w, List<BlockPos> bi, Direction huong) {
		chay("pittong");
		if (!w.isClientSide() && CongTac.bat("cuudao")) DauViTri.day(w, bi, huong, o -> NgheStat.quangTuRoi(w.getBlockState(o).getBlock()));
	}

	public static void truocKhiLuu(PlayerList ds) {
		chay("luu");
		if (DqCuuDao.may == null) return;
		DauViTri.ghi();
		for (ServerPlayer p : ds.getPlayers()) TuVi.xa(p);
	}

	/**
	 * place_block của đũa là hàm chung cho đặt, thay, phá và dùng công cụ. Chỉ đặt và thay mới là đặt khối; phá thì ô thành ô vừa phá.
	 * Đọc trường của đũa bằng phản chiếu: mod đổi tên trường thì chỉ mất nguồn này, không sập lúc cấy.
	 */
	public static void duaXay(Object dua, BlockPos o, Item mon) {
		chay("dua");
		if (!CongTac.bat("cuudao")) return;
		try {
			Class<?> lop = dua.getClass();
			if (!(lop.getField("player").get(dua) instanceof ServerPlayer p)) return;
			if (lop.getField("destroy").getBoolean(dua)) DauViTri.pha(DauViTri.Cho.cua(p.level(), o));
			else if (!lop.getField("use").getBoolean(dua) && mon instanceof BlockItem i) NgheStat.dat(p, o, i.getBlock(), "dua");
		} catch (ReflectiveOperationException e) {
			if (!duaHong) LOG.error("[CuuDao] khong doc duoc dua xay, dua khong ra diem va khong ghi dau: {}", e.toString());
			duaHong = true;
		}
	}

	static void dangKy() {
		ServerLivingEntityEvents.AFTER_DEATH.register(NgheViec::chet);
		SuKien.ngheBossHa((ma, duCong, lanDau, trongRaid) -> thuong(duCong, TuVi.LOAI_BOSS + ma, "boss"));
		SuKien.ngheRaidThang(ai -> thuong(ai, TuVi.LOAI_BOSS + "raid", "raid"));
	}

	/** Boss của võ kiếp: hạ nó không tính là chiến tích. */
	public static boolean cuaKiep(Entity e) {
		return e.entityTags().contains(VoKiep.THE);
	}

	/** Người không trực tuyến thì bỏ qua, không ghi nợ. */
	private static void thuong(Set<UUID> ai, String loai, String khoa) {
		MinecraftServer s = DqCuuDao.may;
		if (s == null || !CongTac.bat("cuudao")) return;
		for (UUID id : ai) {
			ServerPlayer p = s.getPlayerList().getPlayer(id);
			if (p != null) TuVi.cong(p, Dao.SATPHAT, loai, CauHinh.diem(Dao.SATPHAT, khoa), true);
		}
	}

	private static void chet(LivingEntity e, DamageSource nguon) {
		if (!NgheStat.dangBat || !(e instanceof Mob m) || !(m instanceof Enemy)) return;
		if (m instanceof OwnableEntity o && o.getOwnerReference() != null) return;
		// đòn cuối không do người (sói nhà, bẫy) thì theo đúng người mà game ghi công
		ServerPlayer p = nguon.getEntity() instanceof ServerPlayer a ? a : m.getKillCredit() instanceof ServerPlayer b ? b : null;
		if (p == null || !TuVi.daMo(p)) return;
		var the = m.entityTags();
		for (String t : the) if (t.startsWith("dqboss")) return;
		boolean hang = the.contains("dqquai.hang.tinhnhue") || the.contains("dqquai.hang.hungthan");
		TuVi.congQuai(p, BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString(), CauHinh.diem(Dao.SATPHAT, hang ? "hang" : "quai"), the.contains("quantri.spawner"));
		ChanY.haQuai(p, hang);
	}

	/** Gọi TRƯỚC khi đe lấy món ra: các ô của m còn nguyên, capTra = số cấp sắp trả. */
	public static void de(ServerPlayer p, AnvilMenu m, int capTra) {
		ItemStack phu = m.getSlot(1).getItem();
		if (capTra <= 0 || phu.isEmpty() || p.hasInfiniteMaterials()) return;
		boolean cuongHoa = p.level().getServer().isDedicatedServer() && Sach.cua(phu) == Sach.CUONG_HOA;
		TuVi.cong(p, Dao.PHUKHI, cuongHoa ? "cuonghoa" : "de", CauHinh.diem(Dao.PHUKHI, "de") * capTra, false);
	}

	public static void phuPhep(ServerPlayer p, int dong) {
		TuVi.cong(p, Dao.PHUKHI, "ban", CauHinh.diem(Dao.PHUKHI, "ban") * dong, false);
	}

	public static void mucNoi(ServerPlayer p, ItemStack mon) {
		NgheStat.an(p, mon.getItem(), 1);
	}

	public static void sinh(ServerPlayer p, Animal con) {
		TuVi.cong(p, Dao.NGUTHU, BuiltInRegistries.ENTITY_TYPE.getKey(con.getType()).toString(), CauHinh.diem(Dao.NGUTHU, "sinh"), false);
	}

	public static void thuan(ServerPlayer p, Animal con) {
		TuVi.cong(p, Dao.NGUTHU, "thuan", CauHinh.diem(Dao.NGUTHU, "thuan"), false);
	}

	public static void moRuong(ServerPlayer p) {
		TuVi.cong(p, Dao.VIENDU, "ruong", CauHinh.diem(Dao.VIENDU, "ruong"), true);
	}
}
