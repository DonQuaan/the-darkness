package dq2quai;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.He;
import dq2nen.Khoi2;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import dq2nen.loi.ThamSo;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.ai.behavior.AnimalPanic;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.creaking.Creaking;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import org.jspecify.annotations.Nullable;

/**
 * Sổ các con quái 2.0 đang sống, và chỗ dựng loài từ dq2/quai. Chỉ thẻ, chỉ số và đồ mặc được lưu theo con; nết gắn lại theo thẻ lúc vùng nạp.
 * Mọi hàm chạy trên luồng server.
 */
public final class SoQuai {
	/** Thẻ loài và thẻ của nết gắn thêm giữa chừng (themNet), cả hai được lưu cùng con quái. */
	static final String THE = "dq2.quai.";
	static final String THE_NET = "dq2.net.";
	static final String THE_TRAN = "dq2raid";
	/**
	 * Gói redstone-golem: mỗi giây tìm ravager chưa có thẻ này, thả (khoảng một phần ba số con) một golem đá đỏ 240 hoặc 600 máu ngay chỗ nó đứng rồi
	 * mới gắn thẻ. Gắn sẵn thì loài của mình trên thân ravager không kéo theo con ấy. Raid 1.5 cũng làm vậy (dqraid.Raid.sinh).
	 */
	static final String THE_KHONG_GOLEM = "SRG.Spawn";
	/**
	 * Ô lưu của Runeforged, vốn ghi tinh anh nào đã gọi con này ra. Có ghi thì hệ số rơi của mod ấy về 0, cả đá rune lẫn món cầm tay; bảng rơi đồ rỗng
	 * không chặn được hai thứ ấy vì mod tự quay riêng lúc con quái chết. Không có Runeforged thì game bỏ qua ô lạ.
	 */
	static final String O_NGUOI_GOI = "UltimateArpgEliteSummonerUuid";
	static final int NET_TOI_DA = 4;
	/** Một nết lỗi chừng này lần thì ngắt tới khi mở lại server, như khung cơ chế. */
	private static final int LOI_NGAT = 5;
	/** Dê trung lập luôn còn ít nhất chừng này tick nghỉ húc, sắp cạn thì đặt lại đủ KHOA_HUC. */
	private static final int KHOA_HUC_IT = 600, KHOA_HUC = 24000;

	/** Thân có chỉ số sát thương nhưng trí khôn không bao giờ tự đánh người (ong thì đốt một lần là chết, cáo thì thấy người là né): khung gây đòn chạm hộ. */
	private static final Set<String> KHONG_TU_DANH = Set.of("goat", "allay", "parrot", "axolotl", "frog", "bee", "fox");
	/** Trí khôn heo giữ mối thù với một người chừng này tick, như lúc nó bị đánh. */
	private static final long THU = 600;

	/** Bộ chọn mục tiêu của thân, game để kín. null (phiên bản game đổi tên) thì loài trung lập trên thân quái địch vẫn tự gây sự như thân gốc. */
	static final @Nullable Field CHON_MUC = oKin(Mob.class, "targetSelector");
	/** Bộ chọn việc làm của thân. null thì loài thù địch trên thân thú vẫn né người như thân gốc. */
	static final @Nullable Field CHON_VIEC = oKin(Mob.class, "goalSelector");
	/** Các việc trong trí khôn, xếp theo bậc rồi theo hoạt động. null thì dê, ếch, thú đánh hơi thù địch vẫn hoảng chạy mỗi lần bị đánh. */
	static final @Nullable Field VIEC_TRI = oKin(Brain.class, "availableBehaviorsByPriority");
	/** Các loại việc đang bị khoá trong một bộ chọn. null thì khung không biết hệ khác đang khoá mục tiêu của con quái. */
	private static final @Nullable Field CO_KHOA = oKin(GoalSelector.class, "disabledFlags");

	/** Một món mặc; rgb -1 là không nhuộm. */
	record Do(EquipmentSlot o, Item mon, int rgb) {}

	/** Tham số một nết trên một loài, dựng một lần. */
	record DatNet(String ma, ThamSo p) {}

	/** Một loài đã đọc xong. cham: đòn thân không tự gây được sát thương, khung gây hộ khi chạm người. */
	record Loai(String ma, String ten, String loai, He he, EntityType<?> than, double mau, double danh, boolean cham, double toc, double co,
			List<DatNet> net, List<Do> mac, Map<String, Double> thuong) {
		boolean dich() {
			return loai.equals("thu_dich") || loai.equals("tinh_anh");
		}
	}

	/** Một nết đang gắn trên một con. */
	record Gan(String ma, Net net, Net.Con con) {}

	/** Một con đang sống. */
	static final class Song {
		final Mob m;
		final Loai loai;
		final List<Gan> net = new ArrayList<>(NET_TOI_DA);
		/** Tick của đòn chạm gần nhất. */
		int chamLuc = Integer.MIN_VALUE / 2;
		/** Đang ở trong Net.danhTrung của con này: đòn do chính nết ấy gây ra không gọi lại nết. */
		boolean dangTrung;
		/** Khung đang gây đòn chạm hộ con này: đòn ấy đúng bằng số "danh" của loài, chưa có phần nào các nết cộng vào chỉ số đánh tay. */
		boolean dangCham;

		Song(Mob m, Loai loai) {
			this.m = m;
			this.loai = loai;
		}

		boolean co(String ma) {
			for (Gan g : net) if (g.ma.equals(ma)) return true;
			return false;
		}
	}

	static final Map<UUID, Song> SO = new LinkedHashMap<>();
	private static final Map<String, Optional<Loai>> LOAI = new HashMap<>();
	private static final Map<String, Optional<Net>> NET = new HashMap<>();
	private static final Map<String, ThamSo> MAC_DINH = new HashMap<>();
	private static final Map<String, Integer> LOI = new HashMap<>();

	private SoQuai() {}

	/**
	 * Biến một con vừa dựng (chưa hoặc vừa thêm vào thế giới) thành loài ma: tên, chỉ số, đồ mặc, thẻ, nết. false: không có loài này, sai thân,
	 * hoặc công tắc nd.quai đang tắt. Máu được đặt đầy; muốn nó ít máu hơn thì đặt lại SAU khi con quái đã vào thế giới, vì Runeforged gắn cấp cho
	 * quái mới đúng lúc ấy và đổ đầy máu.
	 */
	public static boolean mac(Mob m, String ma, @Nullable UUID tran) {
		if (!Bat.co("nd.quai") || !(m.level() instanceof ServerLevel)) return false;
		Loai l = loai(ma);
		if (l == null || m.getType() != l.than) return false;
		goThe(m);
		m.addTag(THE + ma);
		if (tran != null) m.addTag(THE_TRAN);
		if (m instanceof Ravager) m.addTag(THE_KHONG_GOLEM);
		m.setCustomName(Component.literal(l.ten).withStyle(x -> x.withColor(l.he.rgb()).withBold(l.loai.equals("tinh_anh"))));
		m.setCustomNameVisible(false);
		// heo ở ngoài Nether hoá xác sống là thành con khác, mất loài: giữ nguyên thân
		if (m instanceof AbstractPiglin x) x.setImmuneToZombification(true);
		if (m instanceof Hoglin x) x.setImmuneToZombification(true);
		// thân nhầy cỡ 1 không gây được sát thương; đổi cỡ sẽ đặt lại chỉ số nên phải làm trước
		if (l.danh > 0 && m instanceof AbstractCubeMob x && x.getSize() < 2) x.setSize(2, true);
		chiSo(m, l);
		doMac(m, l);
		giuHoa(m, l);
		Song s = new Song(m, l);
		for (DatNet n : l.net) ganNet(s, n.ma, n.p);
		SO.put(m.getUUID(), s);
		for (Gan g : List.copyOf(s.net)) chay(g, x -> x.net.sinh(x.con));
		return true;
	}

	/** Gắn thêm một nết với tham số mặc định vào con đang sống; false khi con không trong sổ hoặc đã đủ 4 nết. */
	public static boolean themNet(Mob m, String net) {
		Song s = cua(m);
		if (s == null || !Bat.co("nd.quai") || !themMacDinh(s, net)) return false;
		m.addTag(THE_NET + net);
		chay(s.net.getLast(), x -> x.net.sinh(x.con));
		return true;
	}

	/** Phần lưu của con do nết sinh ra (tách đôi, gọi bầy): chết không rơi gì, cả đồ gốc của thân lẫn đồ Runeforged tự quay. */
	static void khongRoi(CompoundTag t, UUID me) {
		t.putString("DeathLootTable", "minecraft:empty");
		t.putString(O_NGUOI_GOI, me.toString());
	}

	/** Có đang mang nết này không. */
	public static boolean coNet(Mob m, String net) {
		Song s = cua(m);
		return s != null && s.co(net);
	}

	// ---------- Sổ ----------
	static @Nullable Song cua(Entity e) {
		if (SO.isEmpty()) return null;
		Song s = SO.get(e.getUUID());
		return s != null && s.m == e ? s : null;
	}

	/** Con mang thẻ loài vừa được nạp: gắn lại nết, không đụng chỉ số đã lưu. Con vừa mac() xong thì đã có trong sổ. */
	static void nap(Entity e) {
		if (e.entityTags().isEmpty() || !(e instanceof Mob m) || cua(m) != null) return;
		String ma = the(m);
		Loai l = ma.isEmpty() ? null : loai(ma);
		if (l == null || m.getType() != l.than || coChu(m)) return;
		Song s = new Song(m, l);
		for (DatNet n : l.net) ganNet(s, n.ma, n.p);
		for (String t : List.copyOf(m.entityTags())) if (t.startsWith(THE_NET)) themMacDinh(s, t.substring(THE_NET.length()));
		SO.put(m.getUUID(), s);
		giuHoa(m, l);
	}

	static void bo(Entity e) {
		if (cua(e) != null) SO.remove(e.getUUID());
	}

	/** Con hoá thành con khác (ngâm nước, thân nhầy tách đôi) chép cả thẻ lẫn tên sang: con mới là quái thường, không thưởng thêm lần nữa. */
	static void hoaCon(Mob moi) {
		// game chép cả thẻ sang con mới. Xác dân được chữa thành dân làng thì không còn là quái của trận nào: gỡ thẻ trận, kẻo chiêu của người chơi và việc dọn sân coi nó là quái.
		if (!(moi instanceof Enemy)) moi.removeTag(THE_TRAN);
		String ma = the(moi);
		if (ma.isEmpty()) return;
		Loai l = loai(ma);
		if (l != null && moi.getCustomName() != null && moi.getCustomName().getString().equals(l.ten)) moi.setCustomName(null);
		goThe(moi);
		bo(moi);
	}

	/** Bỏ thẻ loài và thẻ nết thêm; chỉ số, tên giữ nguyên. */
	static void goThe(Mob m) {
		if (m.entityTags().isEmpty()) return;
		for (String t : List.copyOf(m.entityTags())) if (t.startsWith(THE) || t.startsWith(THE_NET)) m.removeTag(t);
	}

	static String the(Entity e) {
		for (String t : e.entityTags()) if (t.startsWith(THE)) return t.substring(THE.length());
		return "";
	}

	/** Đã được thuần: từ lúc ấy là thú nuôi, không phải quái. */
	static boolean coChu(Mob m) {
		return m instanceof OwnableEntity o && o.getOwnerReference() != null;
	}

	static void quenHet() {
		SO.clear();
		LOI.clear();
	}

	private static @Nullable Field oKin(Class<?> lop, String ten) {
		try {
			Field f = lop.getDeclaredField(ten);
			f.setAccessible(true);
			return f;
		} catch (ReflectiveOperationException | RuntimeException e) {
			Khoi2.LOG.error("[2.0] khong mo duoc {} cua quai", ten, e);
			return null;
		}
	}

	/** Loài không thù địch mà thân tự nhắm người (xương khô, bọ bạc); enderman, heo xác sống vốn chỉ đánh khi bị gây nên để nguyên. */
	static boolean canGiuHoa(boolean loaiDich, boolean thanDich, boolean thanTrungTinh) {
		return !loaiDich && thanDich && !thanTrungTinh;
	}

	/** Bỏ các việc "thấy là nhắm" của thân, giữ việc đánh trả. Thân dựng lại việc của nó mỗi lần nạp nên phải làm lại lúc ấy. */
	static void giuHoa(Mob m, Loai l) {
		giuDe(m, l);
		boNe(m, l);
		if (CHON_MUC == null || !canGiuHoa(l.dich(), m instanceof Enemy, m instanceof NeutralMob)) return;
		try {
			((GoalSelector) CHON_MUC.get(m)).removeAllGoals(g -> g instanceof NearestAttackableTargetGoal<?>);
		} catch (IllegalAccessException e) {
			Khoi2.LOG.error("[2.0] khong giu hoa duoc {}", l.ma, e);
		}
	}

	/**
	 * Thân thú gốc thấy người là né (cáo, mèo rừng, cá nóc), bị đánh thì hoảng chạy: loài thù địch bỏ hai việc ấy, không thì nó chẳng bao giờ tới gần.
	 * Con biết nổi giận (sói, gấu, người sắt) chỉ hoảng vì cháy nên để nguyên. Cáo trung lập cũng bỏ, vì bị chọc là nó phải quay lại đánh. Đòn của cáo
	 * do khung gây, nên bỏ cú cắn gốc kẻo một lần áp sát ăn hai đòn. Dê, ếch, thú đánh hơi hoảng bằng trí khôn chứ không bằng việc của thân.
	 */
	static void boNe(Mob m, Loai l) {
		if (CHON_VIEC == null || l.danh <= 0 || m instanceof Enemy || !l.dich() && !(m instanceof Fox)) return;
		try {
			((GoalSelector) CHON_VIEC.get(m)).removeAllGoals(g -> g instanceof AvoidEntityGoal<?> || g instanceof PanicGoal && !(m instanceof NeutralMob) || g instanceof MeleeAttackGoal && m instanceof Fox);
		} catch (IllegalAccessException e) {
			Khoi2.LOG.error("[2.0] khong bo duoc viec ne nguoi cua {}", l.ma, e);
		}
		if (l.dich()) boHoang(m.getBrain());
	}

	/** Bỏ việc hoảng chạy khỏi trí khôn: cứ tới sát người là nó lại chạy ra, suốt năm sáu giây sau mỗi nhát bị đánh. */
	static void boHoang(Brain<?> b) {
		if (VIEC_TRI == null) return;
		try {
			for (Object bac : ((Map<?, ?>) VIEC_TRI.get(b)).values())
				for (Object viec : ((Map<?, ?>) bac).values()) ((Set<?>) viec).removeIf(v -> v instanceof AnimalPanic<?>);
		} catch (IllegalAccessException e) {
			Khoi2.LOG.error("[2.0] khong bo duoc viec hoang chay", e);
		}
	}

	// ---------- Mục tiêu ----------
	/** Thân đánh người theo trí nhớ (Brain): ô mục tiêu thường của Mob không có tác dụng gì với chúng. */
	public static boolean danhTheoTri(Mob m) {
		return m instanceof AbstractPiglin || m instanceof Hoglin || m instanceof Zoglin || m instanceof Breeze || m instanceof Creaking || m instanceof AbstractNautilus;
	}

	/**
	 * Chỉ mục tiêu cho một con, đúng chỗ mà thân ấy đọc. Khung, nết, cơ chế và vai đều chỉ qua đây. Hàm không xét gì thêm: người có thể
	 * đang đứng xa hay khuất thì hỏi tamNham và conThay trước, không thì mục tiêu chớp tắt.
	 */
	public static void nham(Mob m, LivingEntity dich) {
		m.setTarget(dich);
		// cáo đang ngồi ngó quanh thì ngồi tiếp cả chục giây: việc né và việc cắn vốn ngắt được nó thì khung đã bỏ
		if (m instanceof Fox x) x.setSitting(false);
		if (danhTheoTri(m)) nhoDich(m.getBrain(), dich, !(m instanceof AbstractNautilus));
	}

	/**
	 * Ép được người đứng cách tối đa bao nhiêu khối, không quá xa. Họ piglin và breeze tự bỏ người ngoài tầm nhìn (FOLLOW_RANGE) của thân: ép tiếp
	 * thì mục tiêu chớp tắt. Hoglin, zoglin không xét tầm khi giữ mục tiêu.
	 */
	public static double tamNham(Mob m, double xa) {
		return m instanceof AbstractPiglin || m instanceof Breeze ? Math.min(xa, m.getAttributeValue(Attributes.FOLLOW_RANGE)) : xa;
	}

	/**
	 * Chỉ sang người này thì thân có giữ không, xét riêng chuyện khuất. Người gỗ bỏ ngay ai không nằm trong những người nó đang thấy, breeze bỏ
	 * người khuất quá 5 giây. Đang nhắm sẵn thì luôn đúng: để não tự buông, người chơi thò ra thụt vào không làm nó đổi qua đổi lại.
	 */
	public static boolean conThay(Mob m, LivingEntity dich) {
		if (!(m instanceof Creaking || m instanceof Breeze) || m.isNoAi() || m.getTarget() == dich) return true;
		if (m instanceof Breeze) return m.getSensing().hasLineOfSight(dich);
		return m.getBrain().getMemory(MemoryModuleType.NEAREST_VISIBLE_ATTACKABLE_PLAYERS).filter(ds -> ds.contains(dich)).isPresent();
	}

	/** Heo và ốc anh vũ bỏ ngay mục tiêu không phải người nó đang thù, nên phải ghi cả mối thù. Ốc anh vũ thù ai thì tự chọn lúc lao, không ghi thẳng mục tiêu. */
	public static void nhoDich(Brain<?> b, LivingEntity dich, boolean ngay) {
		b.setMemoryWithExpiry(MemoryModuleType.ANGRY_AT, dich.getUUID(), THU);
		if (ngay) b.setMemory(MemoryModuleType.ATTACK_TARGET, dich);
	}

	/** Thôi nhắm. Với thân có trí nhớ, setTarget(null) không xoá được gì: phải quên cả mục tiêu, mối thù và chỗ đang đi tới vì mục tiêu ấy. */
	static void boNham(Mob m) {
		m.setTarget(null);
		quenDich(m.getBrain());
	}

	static void quenDich(Brain<?> b) {
		b.eraseMemory(MemoryModuleType.ANGRY_AT);
		if (!b.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) return; // chỗ đang đi không phải vì mục tiêu thì để yên
		b.eraseMemory(MemoryModuleType.ATTACK_TARGET);
		b.eraseMemory(MemoryModuleType.WALK_TARGET);
	}

	/** Khoá: thân thôi tự nhắm bất cứ ai cho tới lúc mở. Không lưu cùng con quái, nạp lại vùng là tự mở. */
	static void khoaNham(Mob m, boolean khoa) {
		if (CHON_MUC == null) return;
		try {
			((GoalSelector) CHON_MUC.get(m)).setControlFlag(Goal.Flag.TARGET, !khoa);
		} catch (IllegalAccessException e) {
			Khoi2.LOG.error("[2.0] khong khoa duoc bo chon muc tieu", e);
		}
	}

	/** Bộ chọn mục tiêu của con này đang bị khoá: đang ôm đồ cắp, hoặc hệ khác bắt nó bỏ chạy (bầy vừa mất đầu đàn). */
	static boolean dangKhoa(Mob m) {
		if (CHON_MUC == null || CO_KHOA == null) return false;
		try {
			return ((Set<?>) CO_KHOA.get(CHON_MUC.get(m))).contains(Goal.Flag.TARGET);
		} catch (IllegalAccessException e) {
			return false;
		}
	}

	/**
	 * Dê gốc cứ vài phút lại húc ai đứng im gần nó, đau bằng số đánh của loài. Loài trung lập trên thân dê thì không: để yên là không sao, bị chọc
	 * thì đã có đòn chạm và nết đánh trả. Dê hiền giữ cú húc gốc, nó chỉ đẩy chứ không đau.
	 */
	static void giuDe(Mob m, Loai l) {
		if (m instanceof Goat && l.loai.equals("trung_lap")) khoaHuc(m.getBrain());
	}

	/** Trí khôn của dê chỉ tìm người để húc khi ô nhớ "đang nghỉ húc" trống. */
	static void khoaHuc(Brain<?> b) {
		if (b.getMemory(MemoryModuleType.RAM_COOLDOWN_TICKS).orElse(0) < KHOA_HUC_IT) b.setMemory(MemoryModuleType.RAM_COOLDOWN_TICKS, KHOA_HUC);
	}

	// ---------- Nết ----------
	private static boolean ganNet(Song s, String ma, ThamSo p) {
		Net n = net(ma);
		if (n == null || s.net.size() >= NET_TOI_DA || s.co(ma)) return false;
		return s.net.add(new Gan(ma, n, new Net.Con(s.m, s.loai.ma, s.loai.he, p)));
	}

	private static boolean themMacDinh(Song s, String ma) {
		JsonObject khai = Kho2.mot("net", ma);
		if (khai == null) return false;
		return ganNet(s, ma, MAC_DINH.computeIfAbsent(ma + "|" + s.loai.he.ma(), k -> new ThamSo(khai, new JsonObject(), s.loai.he.rgb())));
	}

	/** Lớp của một nết, dựng một lần; null khi lớp thiếu hoặc hỏng (loài vẫn sống, chỉ thiếu nết ấy). */
	static @Nullable Net net(String ma) {
		Optional<Net> n = NET.get(ma);
		if (n != null) return n.orElse(null);
		Net moi = null;
		JsonObject khai = Kho2.mot("net", ma);
		try {
			if (khai != null) moi = (Net) Khoi2.dung(Json2.chu(khai, "lop", ""));
			else Khoi2.LOG.warn("[2.0] khong co net {}", ma);
		} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
			Khoi2.LOG.warn("[2.0] khong dung duoc net {}: {}", ma, e.toString());
		}
		NET.put(ma, Optional.ofNullable(moi));
		return moi;
	}

	/** Gọi một móc của nết; lỗi thì ghi lại, lỗi mãi thì ngắt nết ấy. */
	static void chay(Gan g, Consumer<Gan> viec) {
		if (LOI.getOrDefault(g.ma, 0) >= LOI_NGAT) return;
		try {
			viec.accept(g);
		} catch (RuntimeException | LinkageError e) {
			loi(g, e);
		}
	}

	private static void loi(Gan g, Throwable e) {
		int n = LOI.merge(g.ma, 1, Integer::sum);
		Khoi2.LOG.error("[2.0] net {} loi lan {}{}", g.ma, n, n >= LOI_NGAT ? ", ngat net nay" : "", e);
	}

	/** Hệ số chịu đòn của mọi nết trên một con: nhân lại rồi ép [0,05; 2,2]. Nết lỗi hoặc trả số lạ thì coi như 1. */
	static double chiu(List<Gan> net, DamageSource s) {
		double v = 1;
		for (int i = 0; i < net.size(); i++) {
			Gan g = net.get(i);
			if (LOI.getOrDefault(g.ma, 0) >= LOI_NGAT) continue;
			try {
				double h = g.net.chiu(g.con, s);
				if (Double.isFinite(h) && h >= 0) v *= h;
			} catch (RuntimeException | LinkageError e) {
				loi(g, e);
			}
		}
		return LuatDon.kep(v, 0.05, 2.2);
	}

	// ---------- Loài ----------
	/** Loài theo mã, đọc một lần; null khi không có hoặc tệp sai. */
	static @Nullable Loai loai(String ma) {
		Optional<Loai> l = LOAI.get(ma);
		if (l != null) return l.orElse(null);
		JsonObject o = Kho2.mot("quai", ma);
		Loai moi = null;
		try {
			if (o != null) moi = doc(ma, o);
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] loai {} sai du lieu", ma, e);
		}
		if (o != null) LOAI.put(ma, Optional.ofNullable(moi)); // mã gõ sai trong lệnh thì không nhớ
		return moi;
	}

	static Loai doc(String ma, JsonObject o) {
		EntityType<?> than = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.withDefaultNamespace(Json2.chu(o, "than", ""))).orElseThrow(() -> new IllegalArgumentException("than la"));
		He he = He.cua(Json2.chu(o, "he", "tro"));
		JsonObject c = o.getAsJsonObject("chi_so");
		double danh = LuatDon.kep(Json2.so(c, "danh", 0), 0, 100);
		List<DatNet> net = new ArrayList<>();
		for (JsonObject n : Json2.ds(o, "net")) {
			JsonObject khai = Kho2.mot("net", Json2.chu(n, "ma", ""));
			if (khai == null) throw new IllegalArgumentException("khong co net " + Json2.chu(n, "ma", "?"));
			net.add(new DatNet(Json2.chu(n, "ma", ""), new ThamSo(khai, n.has("so") ? n.getAsJsonObject("so") : new JsonObject(), he.rgb())));
		}
		List<Do> mac = new ArrayList<>();
		if (o.has("mac")) for (var e : o.getAsJsonObject("mac").entrySet()) {
			JsonObject x = e.getValue().getAsJsonObject();
			String mon = Json2.chu(x, "mon", "");
			mac.add(new Do(EquipmentSlot.valueOf(e.getKey()), BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace(mon)).orElseThrow(() -> new IllegalArgumentException("khong co mon " + mon)),
				x.has("nhuom") ? He.rgb(Json2.chu(x, "nhuom", "FFFFFF")) : -1));
		}
		Map<String, Double> thuong = new LinkedHashMap<>();
		if (o.has("thuong")) for (var e : o.getAsJsonObject("thuong").entrySet()) thuong.put(e.getKey(), e.getValue().getAsDouble());
		return new Loai(ma, Json2.chu(o, "ten", ma), Json2.chu(o, "loai", "thu_dich"), he, than, LuatDon.kep(Json2.so(c, "mau", 20), 1, 1000), danh,
			danh > 0 && (Json2.co(c, "danh_phep", false) || !tuDanh(than)), LuatDon.kep(Json2.so(c, "toc", 1), 0.2, 3), LuatDon.kep(Json2.so(c, "co", 1), 0.2, 4),
			List.copyOf(net), List.copyOf(mac), Map.copyOf(thuong));
	}

	/** Thân này tự đánh được người khi có mục tiêu: có chỉ số sát thương và có đòn của riêng nó. */
	@SuppressWarnings("unchecked")
	static boolean tuDanh(EntityType<?> than) {
		return !KHONG_TU_DANH.contains(BuiltInRegistries.ENTITY_TYPE.getKey(than).getPath()) && DefaultAttributes.hasSupplier(than)
			&& DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) than).hasAttribute(Attributes.ATTACK_DAMAGE);
	}

	/** Máu và sát thương đặt thẳng vào số gốc (hạng quái cũ còn nhân lên trên), tốc và cỡ là hệ số theo mã riêng: chạy lại không cộng dồn. */
	private static void chiSo(Mob m, Loai l) {
		goc(m, Attributes.MAX_HEALTH, l.mau);
		if (!giuDanhThan(l.than, l.danh)) goc(m, Attributes.ATTACK_DAMAGE, l.danh);
		heSo(m, Attributes.MOVEMENT_SPEED, "toc", l.toc);
		heSo(m, Attributes.FLYING_SPEED, "toc", l.toc);
		heSo(m, Attributes.SCALE, "co", l.co);
		m.setHealth(m.getMaxHealth());
	}

	/**
	 * Ếch nuốt nham con, nhầy con bằng chính sức đánh của thân, về 0 thì không ăn được và không nhả đèn. Ếch hiền vì thế giữ số gốc; nó không tự
	 * đánh người, còn chiêu của nết hỏi số đánh của loài (NetNhayCao.satThuong) nên vẫn không gây đau.
	 */
	static boolean giuDanhThan(EntityType<?> than, double danh) {
		return danh <= 0 && than == EntityTypes.FROG;
	}

	private static void goc(Mob m, Holder<Attribute> a, double v) {
		var x = m.getAttribute(a);
		if (x != null) x.setBaseValue(v);
	}

	private static void heSo(Mob m, Holder<Attribute> a, String ma, double he) {
		var x = m.getAttribute(a);
		if (x != null) x.addOrReplacePermanentModifier(new AttributeModifier(Identifier.fromNamespaceAndPath("dq2", ma), he - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
	}

	private static void doMac(Mob m, Loai l) {
		for (Do d : l.mac) dat(m, d.o, mon(d));
		if (m.getMainHandItem().isEmpty()) {
			String vk = vuKhiThan(BuiltInRegistries.ENTITY_TYPE.getKey(l.than).getPath());
			if (!vk.isEmpty()) dat(m, EquipmentSlot.MAINHAND, new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(vk))));
		}
		// món cầm chỉ để nhìn và để bắn: "danh" trong dữ liệu đã là số của cả đòn
		if (!m.getMainHandItem().isEmpty()) {
			ItemStack s = m.getMainHandItem().copy();
			s.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
			dat(m, EquipmentSlot.MAINHAND, s);
		}
	}

	private static void dat(Mob m, EquipmentSlot o, ItemStack s) {
		m.setItemSlot(o, s);
		m.setDropChance(o, 0);
	}

	/** Đồ mặc chỉ để nhìn: "mau" trong dữ liệu đã là số của cả con, nên giáp, độ cứng, chống hất lùi của món đều bỏ. */
	static ItemStack mon(Do d) {
		ItemStack s = new ItemStack(d.mon);
		s.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		if (d.rgb >= 0) s.set(DataComponents.DYED_COLOR, new DyedItemColor(d.rgb));
		return s;
	}

	/** Món cầm tay của thân khi dựng thẳng (không qua đường sinh tự nhiên nên tay không); rỗng khi thân đánh tay không. */
	static String vuKhiThan(String than) {
		return switch (than) {
			case "skeleton", "stray", "bogged", "parched", "illusioner" -> "bow";
			case "wither_skeleton" -> "stone_sword";
			case "pillager" -> "crossbow";
			case "vindicator" -> "iron_axe";
			case "vex" -> "iron_sword";
			case "piglin", "zombified_piglin" -> "golden_sword";
			case "piglin_brute" -> "golden_axe";
			default -> "";
		};
	}
}
