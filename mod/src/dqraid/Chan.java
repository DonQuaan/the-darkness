package dqraid;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import org.jspecify.annotations.Nullable;

/** Rào chắn: quái raid và boss không đổi khối nào, chỉ làm đau người chơi (và golem, thú đang đánh nó). Dọn đồ mồ côi. */
public final class Chan {
	static final String THE = "dqraid";
	static final String DO = "dqraid.do";
	/** Thực thể của raid đang sống. Mang tag dqraid mà không ở đây là đồ mồ côi. */
	static final Set<UUID> song = new HashSet<>();
	static final Set<Entity> huy = new HashSet<>();
	/**
	 * Quái do con khác gọi ra, nhân ra, thuộc loài có trần trong cả phiên. Sổ đợt không có chúng nên phải đếm riêng.
	 * Giữ theo UUID: chunk cất rồi nạp lại thì game dựng một thân mới cùng UUID, sổ phải trỏ sang thân mới (khiNap).
	 */
	private static final Map<UUID, Mob> keo = new HashMap<>();
	/** Tick lần đầu thấy một con trong keo đang nằm ở chunk đã cất. */
	private static final Map<UUID, Integer> vang = new HashMap<>();
	/** Quái raid (hay boss) đang tick, đang chết. */
	private static @Nullable Entity tac;

	private Chan() {}

	static boolean cuaRaid(Entity e) {
		for (String t : e.entityTags()) if (t.startsWith(THE)) return true;
		return false;
	}

	/** Của raid hoặc boss: đều không được đụng vào khối. */
	static boolean cam(Entity e) {
		if (e == null) return false;
		for (String t : e.entityTags()) if (t.startsWith(THE) || t.startsWith("dqboss")) return true;
		return false;
	}

	public static @Nullable Entity tac(Entity e) {
		Entity cu = tac;
		tac = !e.entityTags().isEmpty() && cam(e) ? e : null;
		return cu;
	}

	public static void xong(@Nullable Entity cu) {
		tac = cu;
	}

	public static boolean chanKhoi() {
		return tac != null;
	}

	/** Lửa, độc không mang tên kẻ gây ra nên duocDanh không chặn được: chặn ngay lúc châm, lúc dính. */
	public static boolean camDot(Entity nan) {
		return tac != null && tac != nan && !duocNham(nan);
	}

	/** Quái raid hay boss không được dời chỗ thứ nó không được đụng; dời quái với nhau thì vẫn được. */
	public static boolean camDoiCho(Entity nan) {
		return !cam(nan) && camDot(nan);
	}

	/**
	 * Nổ, gạt, húc của quái raid hay boss đẩy cả thứ nó không làm đau được (game tính sát thương và lực đẩy riêng): giá treo, dân làng, thú trong nhà
	 * bị hất đi vài khối, khung và tranh thì rớt luôn. Vật vừa tạo (chưa qua tick nào, đang được đặt vận tốc đầu), đạn và khối rơi không tính.
	 */
	public static boolean camDay(Entity nan) {
		return tac != null && tac != nan && nan.tickCount > 0 && (nan instanceof LivingEntity || nan instanceof VehicleEntity || nan instanceof BlockAttachedEntity) && camDoiCho(nan);
	}

	/** Thú của người chơi. Chủ đang vắng thì game không trả về ai; thú đã thuần mà không rõ chủ là quái thì vẫn tính là của người chơi. */
	static boolean thuNha(Entity e) {
		if (!(e instanceof OwnableEntity o) || o.getOwnerReference() == null) return false;
		LivingEntity chu = o.getOwner();
		return chu instanceof Player || chu == null && e instanceof TamableAnimal t && t.isTame();
	}

	/**
	 * Đạn, nanh, vex, khối ném... sinh ra trong lúc quái raid đang tick cũng là của raid. Trừ thú của người chơi: vẹt trên vai bị đánh rơi xuống
	 * là game dựng lại nó ngay giữa đòn của con quái, gắn dấu raid cho nó thì hết raid nó bị xoá mất.
	 */
	static void khiNap(Entity e) {
		// quái raid chết mới rơi ra chiến lợi phẩm; con đang chết mà nổ hạ luôn một người thì đồ của người ấy không phải chiến lợi phẩm
		if (e instanceof ItemEntity i && tac instanceof LivingEntity l && l.isDeadOrDying() && cuaRaid(l)
			&& i.level().players().stream().noneMatch(x -> x.isDeadOrDying() && x.deathTime == 0 && x.distanceToSqr(i) < 9)) Kho.nhan(i);
		if (e instanceof ItemEntity || e instanceof ExperienceOrb || e instanceof Player) return;
		if (thuNha(e)) {
			e.removeTag(DO); // con đã dính dấu từ bản trước, còn đậu trên vai
			return;
		}
		if (Raid.nhanLai(e)) return;
		if (tac != null && cuaRaid(tac) && !cuaRaid(e)) {
			e.addTag(DO);
			if (e instanceof Mob m && CauHinh.tranLoai.containsKey(BeQuai.ma(m))) {
				if (Raid.dayTran(BeQuai.ma(m))) { // shulker nhân đôi, tinh anh Runeforged gọi đồng loại: cũng không vượt trần
					huy.add(e);
					return;
				}
				keo.put(m.getUUID(), m);
			}
			song.add(e.getUUID());
		} else if (!e.entityTags().isEmpty() && cuaRaid(e)) {
			if (!song.contains(e.getUUID())) huy.add(e); // không xoá ngay giữa lúc chunk đang nạp
			else if (e instanceof Mob m && keo.containsKey(m.getUUID())) keo.put(m.getUUID(), m); // con được gọi thêm trở lại sau khi chunk cất: nhận thân mới
		}
	}

	/** Bị cất theo chunk (còn trên đĩa, có thể trở lại), không phải chết hay bị xoá. */
	private static boolean catTam(Entity e) {
		return e.isRemoved() && e.getRemovalReason() != null && e.getRemovalReason().shouldSave();
	}

	/** Các con được gọi thêm còn sống trong thế giới. */
	static java.util.Collection<Mob> conKeo() {
		return keo.values();
	}

	/** Thân hiện tại của con được gọi thêm có UUID này, null nếu sổ không có. Cho bộ tự kiểm. */
	static @Nullable Mob keoCua(UUID u) {
		return keo.get(u);
	}

	/** Hết raid: sổ quái được gọi thêm cũng xoá; con còn nằm trong chunk đã cất bị dọn lúc nạp lại vì không còn tên trong song. */
	static void quenKeo() {
		keo.clear();
		vang.clear();
	}

	public static boolean duocDanh(Entity nan, DamageSource s) {
		Entity ai = s.getEntity();
		Entity dan = s.getDirectEntity();
		// lửa còn cháy không mang tên ai (phép của quái mod, tên lửa): đang raid thì dân làng, thú, giá treo gần chiến trường không chết cháy
		if (s.is(DamageTypes.ON_FIRE) && !(nan instanceof Player) && !(nan instanceof Enemy) && !cam(nan) && Raid.gianTran(nan)) {
			nan.clearFire();
			return false;
		}
		// cả boss và lính của boss, không riêng quái raid. Đòn không mang tên ai (nanh đã mất chủ, phép của quái mod) mà ra trong lượt tick của chúng thì cũng là của chúng
		if (!cam(ai) && !cam(dan) && (ai != null || dan != null || !camDot(nan))) return true;
		return duocNham(nan);
	}

	public static boolean duocNham(Entity nan) {
		if (nan instanceof Player) return true;
		if (cam(nan)) return false;
		boolean phe = nan instanceof AbstractGolem || nan instanceof OwnableEntity o && o.getOwner() != null;
		if (!phe || !(nan instanceof Mob m)) return false;
		return m.getTarget() != null && cam(m.getTarget());
	}

	/**
	 * Dọn đồ mồ côi. Xoá một con slime đang chết thì game tách nó thành các con nhỏ mang cùng dấu raid, chúng vào lại huy ngay giữa vòng duyệt
	 * (lỗi huỷ raid tối 25/12): nên chép ra rồi mới duyệt, lặp tới khi hết. Mỗi lần tách nhỏ đi một nửa nên chỉ vài vòng.
	 */
	static void don() {
		for (int i = 0; i < 16 && !huy.isEmpty(); i++) {
			List<Entity> ds = List.copyOf(huy);
			huy.clear();
			for (Entity e : ds) if (!e.isRemoved()) e.discard();
		}
	}

	/**
	 * Số con được gọi thêm của loài này còn sống. Con đang nằm trong chunk đã cất vẫn tính vì nó còn trên đĩa và sẽ trở lại; vắng quá
	 * doiNapLai giây (như quái trong sổ đợt) thì thôi giữ chỗ và gạch tên, lúc nạp lại khiNap dọn nó. Không có hạn thì một con phantom bay
	 * khỏi vùng nạp chiếm chỗ trong trần loài tới hết raid.
	 */
	static int demKeo(String id) {
		if (keo.isEmpty()) return 0;
		keo.values().removeIf(m -> {
			UUID u = m.getUUID();
			if (!m.isRemoved() && !m.isDeadOrDying()) {
				vang.remove(u);
				return false;
			}
			if (m.isDeadOrDying() || !catTam(m)) {
				vang.remove(u);
				return true;
			}
			int nay = m.level().getServer().getTickCount();
			Integer tu = vang.putIfAbsent(u, nay);
			if (tu == null || nay - tu <= CauHinh.doiNapLai * 20) return false;
			vang.remove(u);
			song.remove(u);
			return true;
		});
		return (int) keo.values().stream().filter(m -> BeQuai.ma(m).equals(id)).count();
	}

	/** Hết đợt: con hạng nguy hiểm được gọi thêm cũng không ở lại. Con đang nằm trong chunk đã cất thì gạch tên khỏi song, lúc nạp lại khiNap dọn nó. */
	static int boKeo() {
		int n = 0;
		for (Mob m : List.copyOf(keo.values())) {
			if (m.isDeadOrDying() || m.isRemoved() && !catTam(m) || !BeQuai.nguyHiem(BeQuai.ma(m))) continue;
			song.remove(m.getUUID());
			keo.remove(m.getUUID());
			vang.remove(m.getUUID());
			if (!m.isRemoved()) m.discard();
			n++;
		}
		return n;
	}
}
