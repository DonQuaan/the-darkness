package dqboss;

import com.google.gson.JsonElement;
import dq2nen.Noi;
import dq2vai.VaiThietVe;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.ThoiQuen;
import dqchung.TreoMay;
import dqchung.VienSang;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Một trận đánh boss: máu theo số người, giai đoạn, ra chiêu, đi lại, chống mẹo, dọn dẹp. */
final class Tran {
	private static final double TAM_NGHE = 64;
	private static final double GAN_CONG = 48;
	/** Trần vật trang trí của mỗi trận: thứ bị cắt trước. */
	static final int TRAN_TRANG_TRI = 90;
	/** Vệt báo và đạn có ngân sách riêng, rộng: chỉ để chặn lỗi rải vô hạn. */
	static final int TRAN_BAO = 320;
	/** Công tắc boss15.khung bật thì đòn nào cũng báo trước ít nhất chừng này tick. */
	private static final int BAO_KHUNG = 24;
	/** 60 giây, đếm theo nhịp nửa giây. */
	private static final int DU_CO_MAT = 120;
	/** Vắng người thì mỗi nửa giây hồi chừng này máu tối đa. */
	private static final float HOI_MOI_NHIP = 0.02f;
	/** Câu gặp lại để sau câu ra mắt: quá 8 giây mới không bị bộ xếp bỏ. */
	private static final int GAP_LAI = 200;
	/** Công tắc boss15.pha: khoảng thở kẹp trong 3 đến 6 giây. */
	private static final int THO_IT_NHAT = 60;
	private static final int THO_NHIEU_NHAT = 120;
	/** Công tắc boss15.khung: số tick vung báo trước mỗi nhát chém thường. */
	private static final int BAO_CHEM = 24;
	/** Đòn giả: một lần trong chừng này chiêu; tỷ lệ nhử không quá trần. */
	private static final int CACH_GIA = 4;
	private static final double TRAN_NHU = 0.3;
	/** Trần xác suất đoán của một boss, dù bảng khai cao hơn. */
	private static final double TRAN_DOAN = 0.7;
	/** Chiêu bị ngắt thì boss nghỉ ít nhất chừng này tick, và chừng này tick sau mới ngắt được lần nữa. */
	private static final int NGHI_NGAT = 40;
	static final int CACH_NGAT = 160;
	/** Vai ngắt được chiêu. */
	private static final String VAI_NGAT = "thuong_ky";
	/** Trên thân boss đúng trong lúc nhát chém thường gây sát thương: hệ khác nhìn thẻ này để phân biệt với đòn của chiêu. */
	static final String THE_CHEM = "dq2.chem";
	/**
	 * Thân, lính, hộ vệ và bóng của trận boss dữ liệu: Runeforged không được gắn cấp quái. mixin/RuneforgedCapMixin viết lại đúng chuỗi này
	 * (nó ở gói khác nên không đọc được hằng ở đây); không mở đầu bằng «dqboss» vì nhiều chỗ coi thẻ dạng ấy là thân boss.
	 */
	static final String THE_KHONG_CAP = "dq2.khongcap";
	/** Gói dữ liệu redstone-golem thấy thú phá thiếu thẻ này thì gọi một golem đứng cạnh, tức là thêm một con quái lạ giữa sân boss. */
	private static final String THE_KHONG_GOLEM = "SRG.Spawn";
	/** Phần cộng Runeforged gắn theo cấp quái. Gỡ đúng tên, phần cộng của mod này và mod khác giữ nguyên. */
	private static final Map<Holder<Attribute>, List<Identifier>> CAP_QUAI = Map.of(
		Attributes.MAX_HEALTH, List.of(rune("monster_level_health"), rune("monster_level_health_step")),
		Attributes.ATTACK_DAMAGE, List.of(rune("monster_level_attack_damage"), rune("monster_level_attack_damage_step")),
		Attributes.ARMOR, List.of(rune("monster_level_armor")),
		Attributes.ARMOR_TOUGHNESS, List.of(rune("monster_level_armor_toughness")));
	/** Trận thua gần nhất theo mã boss; mất khi tắt server. */
	static final Map<String, XepLoi.Thua> THUA = new HashMap<>();

	final LoaiBoss loai;
	final UUID id;
	final ServerLevel w;
	/** Giữa sân: boss không đi quá xa chỗ này. */
	final Vec3 nha;
	final RandomSource rnd = RandomSource.create();
	/** Nhát chém thường đi đường phép. Boss gốc luôn là không, hai số này cũng vậy. */
	private final boolean chemPhep;
	/** Thân không có sát thương đánh gần: mọi đòn phải đi đường phép, đòn thường không đặt được số. */
	private final boolean thanKhongDon;
	final Map<UUID, Float> gop = new HashMap<>();
	private final ServerBossEvent thanh;
	@Nullable Mob boss;
	/** Thân đang được cho sáng: chunk gỡ nạp thì boss = null nhưng vẫn phải gỡ nó khỏi đội. */
	private @Nullable Mob thanSang;
	/** Boss do raid gọi (RaidApi): hệ số riêng, không tính vào toiDaTran, không tự bỏ đi, không lưu sổ. */
	boolean raid;
	/** Thẻ suất ở dqchung.SuatTai, SoTran xin và trả. Hiện chỉ để đếm: phải nhường thì trận vẫn chạy. */
	dqchung.SuatTai.@Nullable The suat;
	double heMau = 1;
	double heSt = 1;
	double heToc = 1;
	/** Lì Đòn của trận này; boss trong raid dùng chung sổ của phiên raid và để raid ghi. */
	SucBen suc = new SucBen(CauHinh.liDon);
	boolean sucRaid;
	/** Trận không quà: hạ boss không phát đồ, không ghi sổ hạ, sổ tim hay chiến tích. */
	boolean khongQua;
	/** Trận gọi qua Noi.boss với mã trận riêng (raid, thử lửa, cơ chế): bên gọi lo hết quà, phá bộ phận không rơi nguyên liệu. khongQua không phân biệt được vì mọi boss dữ liệu đều mang nó. */
	boolean khongRoi;
	/** Thẻ trên thân boss không quà: sổ tim của mod quản trị nhận ra qua đúng chuỗi này. */
	private static final String THE_KHONG_QUA = "dqboss.khongqua";
	@Nullable Runnable khiHa;
	int gd = 1;
	int nguoi = 1;
	/** Người chơi còn đứng, chế độ sinh tồn, ở trong sân. Cập nhật mỗi nửa giây. */
	private List<ServerPlayer> san = List.of();
	/** Như trên, trừ người vừa hồi sinh đang được che: boss và mọi chiêu chỉ biết tới danh sách này. */
	List<ServerPlayer> gan = List.of();
	@Nullable ServerPlayer muc;
	private int doiMuc;

	Chieu.@Nullable Dien dang;
	@Nullable Chieu chieuDang;
	@Nullable Chieu chieuTruoc;
	/** Công tắc boss15.ngaunhien: túi chiêu, tính khí của trận, số bốc cho biến thể của chiêu đang ra. */
	private final TuiChieu<Chieu> tui = new TuiChieu<>();
	@Nullable TinhKhi tinhKhi;
	private int hatChieu;
	/** Chỉ cho bộ tự kiểm: từ 0 trở lên thì ép dạng chiêu; true thì doan() không bốc xác suất. */
	int epBienThe = -1;
	boolean epDoan;
	/** Trạng thái riêng của boss trong trận (mỗi boss tự khai kiểu). */
	@Nullable Object rieng;
	/** Người bị nhắm trong uuTienChieu chiêu kế. */
	@Nullable ServerPlayer uuTien;
	int uuTienChieu;
	int tDang;
	int nghi = 60;
	int demChieu;
	private final List<Nen> nen = new ArrayList<>();
	/** Vật trang trí và vật báo đòn, mỗi loại một trần; giá trị là tick hết hạn. */
	private final Map<Entity, Integer> vat = new HashMap<>();
	private final Map<Entity, Integer> vet = new HashMap<>();
	private final List<Entity> trangSuc = new ArrayList<>();
	/** Vòng báo mà chiêu đang ra vẽ rồi không giữ lại: cắt chiêu thì trận gỡ hộ. Chỉ boss dữ liệu. */
	private final List<Entity> vongBao = new ArrayList<>();
	/** Đang ở trong một nhịp của chiêu đang ra; luật sân, cách phá và việc nền chạy ngoài lúc này. */
	private boolean trongChieu;
	final Map<UUID, Linh> linh = new HashMap<>();

	int tuoi;
	/** Luật vắng người (boss15.vang): ai đã vào trận, kèm tick thấy gần nhất; chết thì hồi sinh ở bệ. */
	final Map<UUID, Integer> vaoTran = new HashMap<>();
	/** Bệ hồi sinh ngoài sân; null nếu chưa tìm hoặc quanh đây không có chỗ. */
	@Nullable Vec3 be;
	private boolean daTimBe;
	/** Số tick sân vắng tính vào hạn đặt lại (cộng dồn cả trận, hoặc từng lần rời). */
	int vangTong;
	/** Đặt lại lúc boss đang gỡ nạp: nạp lại thì cho đầy máu. */
	boolean choDayMau;
	/** Chết xa tâm sân quá bán kính cộng chừng này (đo ngang) thì không thuộc trận. */
	private static final int BIEN_HOI_SINH = 32;
	/** Hồi sinh ở bệ xong thì quái của trận chưa đụng được trong chừng này tick. */
	private static final int MIEN_HOI_SINH = 60;
	/** Số tick liền không có ai trong sân, tính cả lúc chunk bị gỡ nạp. */
	private int vang;
	private int vangLucRoi;
	/** Phần máu (tỷ lệ) phải bù vì boss lẽ ra đã hồi trong lúc chunk bị gỡ nạp. */
	private float bu;
	private int hoiDon;
	int batTu;
	int choang;
	/** Khoảng thở (boss15.choang lúc đang miễn, hoặc boss15.pha: chung một bộ đếm), thời gian còn miễn choáng, sát thương đã cộng trong lần choáng này. */
	int choangTho;
	/** Khoảng thở đang chạy do tho() gọi: cách phá vẫn làm choáng được. */
	private boolean thoThuong;
	/** Lần choáng đang chạy do cách phá riêng: hết choáng thì có lời. */
	private boolean choangPha;
	int mienChoang;
	float choangDaCong;
	/** Lần choáng đang chạy theo luật mới: có trần cộng thêm và xong thì được miễn. */
	private boolean choangKhung;
	private int phan;
	private boolean phanTruoc;
	/** Số lần có người đánh vào boss lúc nó đang phản đòn, tính cả khi đòn dội lại không ăn. */
	int soDonPhan;
	/** Tuổi trận ở lần chiêu bị ngắt gần nhất. */
	private int lucNgat = -CACH_NGAT;
	/** Số nửa giây mỗi người còn sống, không treo máy, ở trong 48 khối quanh boss. */
	final Map<UUID, Integer> coMat = new HashMap<>();
	/** Lễ vật ai góp gì, để trả lại nếu boss tan mà không bị hạ. */
	final Map<UUID, List<JsonElement>> leVat = new java.util.LinkedHashMap<>();
	private boolean biHa;
	/** Hệ số máu theo đội đang áp lên boss. */
	private double heDaDat = 1;
	/** Còn quái phụ mang cờ này thì boss chưa ăn đòn. */
	int khienLinh;
	private boolean dangAn;
	private int ket;
	private Vec3 choCu = Vec3.ZERO;
	private Vec3 da = Vec3.ZERO;
	private float mauTruoc;
	private boolean raMat;
	private final GiuThan giuThan = new GiuThan();
	/** Phần máu lúc ra mặt: raid nối lại sau khi server tắt thì boss giữ vết thương cũ. */
	float tyLeMau = 1;
	boolean xong;
	/** Chỉ cho bộ tự kiểm: tick đầu tiên của chiêu gây sát thương; không tự ra chiêu. */
	int tTrung = -1;
	int soTrung;
	/** Chỉ cho bộ tự kiểm: số tick báo đầu tiên và ngắn nhất của chiêu vừa ra. */
	int baoDau = -1;
	int baoNgan = -1;
	boolean thu;
	boolean khongChem;
	/** Cách phá Im Lặng đang nghe: boss phải đứng yên một chỗ. Tách khỏi khongChem vì bộ tự kiểm bật cờ ấy cả trận mà vẫn cần luật chống mẹo chạy. */
	boolean dangNghe;
	/** Chỉ cho bộ tự kiểm: chạy ngay trong bước chém. */
	@Nullable Runnable mocChem;
	/** Đòn giả: chiêu thật đang chờ sau dấu hiệu giả; null là không giả. */
	@Nullable Chieu giaThat;
	private int choGia;
	/** Đòn giả đang (hoặc vừa) diễn. */
	private LoaiBoss.@Nullable DonGia giaDon;
	private boolean dangVeGia;
	/** Chỉ cho bộ tự kiểm: từ 0 trở lên thì thay tỷ lệ nhử (không kẹp). */
	double nhuThu = -1;
	/** Nhát chém đang vung (boss15.khung): số tick còn lại và người bị nhắm. */
	private int vung;
	private @Nullable ServerPlayer chemMuc;
	private int hatChem;
	/** Chỉ cho bộ tự kiểm: tuổi trận lúc bắt đầu vung và lúc nhát chém hạ xuống. */
	int lucVung = -1;
	int lucChem = -1;

	private static final class Nen {
		final Chieu.Dien d;
		final @Nullable Chieu c;
		int t;

		Nen(Chieu.Dien d, @Nullable Chieu c) {
			this.d = d;
			this.c = c;
		}
	}

	static final class Linh {
		final Mob m;
		int song;
		final boolean khien;
		final @Nullable Consumer<Vec3> khiChet;

		Linh(Mob m, int song, boolean khien, @Nullable Consumer<Vec3> khiChet) {
			this.m = m;
			this.song = song;
			this.khien = khien;
			this.khiChet = khiChet;
		}
	}

	Tran(LoaiBoss loai, UUID id, ServerLevel w, Vec3 nha) {
		this.loai = loai;
		this.id = id;
		this.w = w;
		this.nha = nha;
		chemPhep = DlNap.chemPhep(loai);
		thanKhongDon = loai.laDuLieu() && !DlNap.coDon(loai.than);
		thanh = new ServerBossEvent(UUID.randomUUID(), tenThanh(), loai.mauThanh, BossBarOverlay.NOTCHED_10);
		thanh.setPlayBossMusic(true);
		thanh.setDarkenScreen(loai.toi);
		thanh.setCreateWorldFog(loai.toi);
	}

	// Lời thoại (công tắc boss15.loi)
	final XepLoi xep = new XepLoi();
	/** Chiêu của đoạn mã đang chạy, để biết đòn nào từ đâu ra. */
	private @Nullable Chieu chieuGay;
	/** Ai từng ở trong trận. */
	private final Set<UUID> tung = new LinkedHashSet<>();
	private final Map<UUID, Integer> donDinh = new HashMap<>();
	private final Map<UUID, Integer> gucDem = new LinkedHashMap<>();
	/** Đã nói cho lần gục này rồi; đứng dậy hay hồi sinh thì ra khỏi sổ. */
	private final Set<UUID> daNga = new HashSet<>();
	private Set<UUID> coTruoc = Set.of();
	private boolean daRoi;
	private int soLanRoi;
	private int lucRoi;
	private boolean daGapLai;

	// Bộ nhớ thói quen (công tắc thoiquen). Ba biến đầu sống qua lần đặt lại: boss vẫn nhớ, tính một trận lúc kết thúc.
	private final Set<UUID> tqCo = new LinkedHashSet<>();
	private @Nullable UUID tqGuc;
	private @Nullable UUID tqDanh;
	/** Chiêu đang được theo dõi; null là không theo dõi. */
	@Nullable Chieu tqChieu;
	/** Người có mặt lúc ra chiêu và chỗ đứng của họ lúc đó. */
	private final Map<ServerPlayer, Vec3> tqMat = new LinkedHashMap<>();
	/** Người đã bị chiêu chạm; tqKhien: trong đó ai đang giơ khiên ở lần chạm đầu, giơ được mấy tick. */
	private final Set<ServerPlayer> tqCham = new HashSet<>();
	private final Map<ServerPlayer, Integer> tqKhien = new HashMap<>();
	/** Chiêu đang theo dõi đã quét vùng trúng hoặc thử gây sát thương. */
	private boolean tqCoVung;
	/** Đang gục và đã hẹn chấm cứu ngay. */
	private final Set<UUID> tqDaGuc = new HashSet<>();
	private final List<TqCuu> tqCuu = new ArrayList<>();
	private record TqCuu(ServerPlayer p, Vec3 guc, double truoc, int han) {}
	/** Giơ khiên quá chừng này tick trước lúc chạm là sớm (0,7 giây). */
	private static final int TQ_KHIEN_SOM = 14;
	private static final int TQ_CUU_SAU = 100;
	/** Chỗ đứng lúc ra chiêu của người chưa đo hướng né. */
	private final Map<ServerPlayer, Vec3> tqCho = new HashMap<>();
	private Vec3 tqBoss = Vec3.ZERO;

	// ---------- Sinh và nhận lại boss ----------
	/** Gọi boss ra tại c (chân boss). Trả null nếu không tạo được. */
	static @Nullable Tran moi(LoaiBoss loai, ServerLevel w, Vec3 c) {
		return moi(loai, w, c, x -> {});
	}

	static @Nullable Tran moi(LoaiBoss loai, ServerLevel w, Vec3 c, Consumer<Tran> dau) {
		if (w.getDifficulty() == Difficulty.PEACEFUL) return null; // vừa ra là game xoá ngay
		Mob m = (Mob) Ve.tao(w, loai.than, "{DeathLootTable:\"minecraft:empty\",PersistenceRequired:1b,CanPickUpLoot:0b,IsImmuneToZombification:1b,CannotBeHunted:1b,Tags:[\"" + DqBoss.THE + "\",\"" + DqBoss.THE + "." + loai.ma + "\"]}", c, w.getRandom().nextFloat() * 360);
		Tran t = new Tran(loai, m.getUUID(), w, c);
		dau.accept(t);
		loai.mac.accept(m, w.registryAccess());
		for (EquipmentSlot o : EquipmentSlot.values()) m.setDropChance(o, 0);
		m.setCustomName(Component.literal(loai.ten).withStyle(ChatFormatting.BOLD).withColor(loai.rgb));
		m.setCustomNameVisible(true);
		t.nguoi = Math.clamp((int) w.players().stream().filter(p -> hopLe(p) && p.position().distanceTo(c) < CauHinh.cua(loai).banKinhSan()).count(), 1, CauHinh.nguoiToiDa);
		SoTran.them(t);
		t.nhan(m);
		m.setHealth(m.getMaxHealth());
		t.raMat = true;
		t.batTu = 60;
		if (m instanceof Ravager) m.addTag(THE_KHONG_GOLEM);
		if (!w.addFreshEntity(m)) {
			VienSang.tat(m);
			SoTran.bo(t);
			return null;
		}
		return t;
	}

	/** Đổi thẻ suất sang loại tính riêng: trận gọi qua RaidApi lúc có raid nhưng không phải trùm của raid ấy. */
	void suatRieng() {
		dqchung.SuatTai.tra(suat);
		suat = dqchung.SuatTai.demBoss(id.toString(), false, () -> SoTran.cua(id) == this);
	}

	/** Boss vừa vào thế giới (mới gọi hoặc chunk nạp lại). */
	void nhan(Mob m) {
		boss = m;
		if (khongQua) m.addTag(THE_KHONG_QUA);
		if (loai.laDuLieu()) m.addTag(THE_KHONG_CAP); // Tran.moi gọi hàm này trước khi thả boss ra
		int du = vang - Math.max(vangLucRoi, CauHinh.hoiMauSauGiay * 20);
		if (du > 0 && !(luatVang() && daVao())) bu = du / 10 * HOI_MOI_NHIP; // vang chỉ về 0 khi có người trong sân (nuaGiay)
		m.removeFreeWill();
		m.setNoAi(loai.kieu != LoaiBoss.Kieu.BO);
		m.setNoGravity(loai.kieu != LoaiBoss.Kieu.BO);
		m.setPersistenceRequired();
		m.skipDropExperience();
		m.setInvisible(false);
		dat(m, Attributes.SCALE, loai.co);
		dat(m, Attributes.ARMOR, loai.giap);
		dat(m, Attributes.ARMOR_TOUGHNESS, loai.giap / 4);
		dat(m, Attributes.KNOCKBACK_RESISTANCE, 1);
		dat(m, Attributes.MOVEMENT_SPEED, loai.tocDo * heToc);
		dat(m, Attributes.FOLLOW_RANGE, 64);
		dat(m, Attributes.STEP_HEIGHT, 1.6);
		dat(m, Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0);
		if (loai.laDuLieu()) {
			giuThan.nhan(m);
			if (loai.kieu == LoaiBoss.Kieu.BO) DuongRong.lap(m, LsCotSup.rongDi(this));
		}
		datMau(true); // hệ số đội có thể đã đổi lúc boss vắng mặt: giữ tỷ lệ máu
		mauTruoc = m.getHealth();
		vienSang();
		if (choDayMau) dayMau();
	}

	/** Boss raid phát sáng theo màu của nó; đang lặn thì tắt cờ sáng, công tắc tắt thì gỡ hẳn. */
	private void vienSang() {
		if (!raid || boss == null) return;
		thanSang = boss;
		if (!CongTac.bat("g3.bosssang")) VienSang.tat(boss);
		else if (dangAn) VienSang.tamTat(boss);
		else VienSang.bat(boss, loai.rgb);
	}

	static void dat(Mob m, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v) {
		var i = m.getAttribute(a);
		if (i != null) i.setBaseValue(v);
	}

	private void datMau(boolean giuTyLe) {
		var a = boss.getAttribute(Attributes.MAX_HEALTH);
		float tyLe = boss.getHealth() / boss.getMaxHealth();
		heDaDat = heNguoi();
		a.setBaseValue(CauHinh.cua(loai).mau() * heMau * CauHinh.heSoMau * heDaDat);
		if (giuTyLe) boss.setHealth(boss.getMaxHealth() * tyLe);
		mauTruoc = boss.getHealth();
	}

	/** Raid giữ cách cũ (theo số người). Boss gọi riêng tính theo những người đã đánh trúng và ai trong đó chưa từng hạ. */
	private double heNguoi() {
		if (raid || !CongTac.bat("g10")) return 1 + CauHinh.mauMoiNguoi * (nguoi - 1);
		return heDoi(gop.size(), (int) gop.keySet().stream().filter(u -> !SoTran.daHa(loai, u)).count());
	}

	/** Đội toàn người chưa hạ thì mỗi người thêm cộng đủ; có người dìu thì mỗi bạn chưa hạ cộng rất ít. */
	static double heDoi(int danh, int chuaHa) {
		int n = Math.min(danh, CauHinh.nguoiToiDa);
		if (n <= 1) return 1;
		if (chuaHa >= danh) return 1 + CauHinh.mauMoiNguoi * (n - 1);
		int moi = Math.min(chuaHa, n - 1);
		return 1 + CauHinh.mauMoiNguoi * (n - moi - 1) + CauHinh.mauMoiBanMoi * moi;
	}

	/** Chunk bị gỡ nạp: dọn quái phụ, vật trưng bày, chờ nạp lại. */
	void roi() {
		vangLucRoi = vang;
		SoTran.dangGo = true;
		try {
			cat();
			if (loai.laDuLieu()) DlTran.roi(this);
			donPhu();
		} finally {
			SoTran.dangGo = false;
		}
		boss = null;
		thanh.removeAllPlayers();
		san = gan = List.of();
		muc = null;
	}

	private void donPhu() {
		for (Linh l : List.copyOf(linh.values())) SoTran.xoa(l.m);
		linh.clear();
		List.copyOf(vat.keySet()).forEach(SoTran::xoa);
		vat.clear();
		List.copyOf(vet.keySet()).forEach(SoTran::xoa);
		vet.clear();
		trangSuc.forEach(SoTran::xoa);
		trangSuc.clear();
		nen.clear();
		khienLinh = 0;
	}

	/** Kết thúc trận, dọn sạch. Boss còn trong thế giới thì biến mất. */
	void ketThuc() {
		if (xong) return;
		if (!biHa) ghiThua();
		xong = true;
		cat();
		if (loai.laDuLieu()) DlTran.xong(this);
		tqKetTran();
		xoaChoang();
		if (thanSang != null) VienSang.tat(thanSang); // sau cat(): hiện hình lại thì viền sáng bật lại
		donPhu();
		thanh.removeAllPlayers();
		if (!biHa) SoTran.hoanLai(leVat); // boss tan hẳn mà không ai hạ: trả lễ vật, ghi cùng một lần với việc bỏ trận khỏi sổ
		leVat.clear();
		SoTran.bo(this);
		if (boss != null && boss.isAlive() && !boss.isRemoved()) boss.discard();
	}

	/** Boss bị gỡ khỏi thế giới mà không phải do chết. Đang giữa lúc game xoá entity nên đồ phụ để cuối tick mới dọn. */
	void biXoa() {
		if (xong) return;
		bao(loai.ten + (w.getDifficulty() == Difficulty.PEACEFUL ? " thấy thế giới Yên bình quá, chán đời bỏ về rồi." : " biến mất không dấu vết. Trận đấu dừng ở đây."));
		boolean cu = SoTran.dangGo;
		SoTran.dangGo = true;
		try {
			ketThuc();
		} finally {
			SoTran.dangGo = cu;
		}
	}

	// ---------- Mỗi tick ----------
	void tick() {
		if (xong) return;
		nhip();
		if (!xong && boss != null && loai.laDuLieu()) giuThan.cuoi(boss);
		if (!xong && !tqCuu.isEmpty()) tqChamCuu();
		if (!xong) noiCho();
	}

	private void nhip() {
		tuoi++;
		if (boss != null && boss.isRemoved()) { // chốt chặn, bình thường SoTran.khiGo đã lo
			if (boss.getRemovalReason().shouldDestroy()) biXoa();
			else roi();
			return;
		}
		// trước mọi lối ra sớm: cuoi() ở tick() luôn chạy, thiếu dau() thì nó nhớ nhầm số mà con thú vừa tự đổi
		if (boss != null && loai.laDuLieu()) giuThan.dau(boss);
		if (boss == null || !w.areEntitiesLoaded(boss.chunkPosition().pack())) {
			if (luatVang() && daVao()) demVang(1);
			else if (++vang > CauHinh.bienMatSauGiay * 20 && !raid) ketThuc();
			return;
		}
		if (!boss.isAlive()) return;
		if (raMat) {
			raMat = false;
			boss.setHealth(Math.max(1, boss.getMaxHealth() * tyLeMau)); // mod khác có thể đã đổi máu tối đa lúc boss vào thế giới
		}
		if (bu > 0) hoiBu();
		if (!sucRaid && suc.dangCho()) for (ServerPlayer p : w.players()) if (trongSan(p)) suc.thay(p);
		locGan();
		if (trangSuc.isEmpty() && !loai.trangSuc.isEmpty() && !dangAn) deoTrangSuc();
		if (tuoi % 10 == 1) nuaGiay();
		if (xong || boss == null) return;
		if (loai.laDuLieu()) {
			DlTran.nhip(this);
			if (xong || boss == null) return;
		}
		donHetHan();
		if (!nen.isEmpty()) for (Nen n : List.copyOf(nen)) { // chép ra vì chiêu có thể thêm việc mới, hoặc boss chết vì gai giáp ngay giữa chừng
			chieuGay = n.c;
			boolean con = n.d.tick(n.t++);
			chieuGay = null;
			if (xong || boss == null) return;
			if (!con) nen.remove(n);
		}
		if (tqChieu != null && dang == null && nen.stream().noneMatch(n -> n.c == tqChieu)) tqChot(true);
		if (tuoi % 2 == 0 && (loai.dungTrang == null || !loai.dungTrang.test(this))) for (Entity e : trangSuc) e.setYRot(Mth.wrapDegrees(e.getYRot() + 4));
		if (phan > 0) phan--;
		if (hoiDon > 0) hoiDon--;
		if (batTu > 0) {
			batTu--;
			if (tuoi % 5 == 0) Ve.vong(w, Ve.bui(loai.rgb, 1.6), boss.position(), boss.getBbWidth() * 0.8 + 0.5);
		}
		mauTruoc = boss.getHealth();
		if (mienChoang > 0) {
			mienChoang--;
			if (tuoi % 10 == 0 && choang == 0 && (luatChoang() || luatPha())) {
				if (loai.dauMien != null) loai.dauMien.accept(this);
				else Ve.vong(w, ParticleTypes.SCRAPE, bung(), boss.getBbWidth() * 0.6 + 0.4);
			}
		}
		if (choang > 0 || choangTho > 0) {
			huyVung();
			if (choang > 0) {
				choang--;
				if (tuoi % 5 == 0) Ve.hat(w, ParticleTypes.CRIT, dinh().add(0, 0.4, 0), 6, 0.5, 0.1);
				if (choang == 0) hetChoang();
			} else {
				if (tuoi % 5 == 0 && luatPha()) Ve.hat(w, ParticleTypes.CLOUD, dinh().add(0, 0.3, 0), 4, 0.4, 0.01);
				choangTho--;
			}
			dung();
			if (loai.kieu == LoaiBoss.Kieu.BAY) roiXuong();
			return;
		}
		if (gan.isEmpty()) {
			// không còn ai để đánh (kể cả lúc người vừa hồi sinh đang được che): bỏ chiêu dở, kẻo hết che nó chạy tiếp và nổ khi hình báo đã tắt
			if (dang != null) {
				cat();
				nghi = Math.max(nghi, 20);
			}
			huyVung();
			dung();
			return;
		}
		chonMuc();
		if (dang != null) {
			Chieu.Dien d = dang;
			boolean con = nhipChieu(d);
			if (xong || boss == null) return;
			if (!con && dang == d) {
				dang = null;
				if (giaThat != null) raThat();
				else {
					nghi = nghiSauChieu();
					thoSau(chieuDang);
				}
			}
			if (choangTho > 0) { // chiêu vừa chạy xin choáng nhưng chỉ được thở, hoặc boss tự thở sau chiêu: tick này cũng không chém
				huyVung();
				dung();
				return;
			}
		} else if (batTu == 0 && !thu && --nghi <= 0) {
			raChieu(null);
			if (xong) return;
		}
		if (muc == null) return;
		if (batTu == 0 && !dangAn && (dang == null || chieuDang.diDuoc())) {
			diLai();
			if (xong) return;
			chem();
			if (xong) return; // chết ngay trong nhát chém (gai giáp): đã dọn, không dựng lại gì
		} else {
			huyVung();
			dung();
			if (loai.kieu != LoaiBoss.Kieu.BO) nhinVe(muc.position());
			else boss.getLookControl().setLookAt(muc, 30, 30);
		}
		if (loai.nen != null) loai.nen.accept(this);
	}

	/** Một nhịp của chiêu đang ra. Trả false khi chiêu tự hết. */
	boolean nhipChieu(Chieu.Dien d) {
		chieuGay = chieuDang;
		boolean con;
		trongChieu = true;
		try {
			con = d.tick(tDang++);
		} finally {
			trongChieu = false;
		}
		chieuGay = null;
		if (dang != d) goVongBao(); // chiêu bị cắt ngay trong nhịp của nó mà sau đó còn vẽ thêm
		else if (!con) vongBao.clear(); // chiêu tự hết thì vòng cũng vừa hết giờ, không phải gỡ
		return con;
	}

	/** Ve.tranPhap vừa vẽ các vật này. Vẽ trong nhịp chiêu của boss dữ liệu thì nhớ lại để gỡ khi chiêu bị cắt. */
	void nhoVongBao(List<Entity> ds) {
		if (!trongChieu || xong || !loai.laDuLieu()) return;
		vongBao.removeIf(Entity::isRemoved);
		vongBao.addAll(ds);
	}

	private void goVongBao() {
		vongBao.forEach(this::boVat);
		vongBao.clear();
	}

	int soVongBao() {
		return vongBao.size();
	}

	/** p còn trong trận: sống, không gục, cùng thế giới, trong sân, không đang được che. Chiêu giữ sẵn người chơi qua nhiều tick phải hỏi lại chỗ này. */
	boolean trongTran(ServerPlayer p) {
		return trongSan(p) && !suc.dangChe(p);
	}

	boolean trongSan(ServerPlayer p) {
		return hopLe(p) && gan(p);
	}

	private boolean gan(ServerPlayer p) {
		return boss != null && p.level() == w && p.distanceTo(boss) < TAM_NGHE + rongThem() && p.position().distanceTo(nha) < banKinh() + 24;
	}

	/** Bán kính sân của boss này. */
	int banKinh() {
		return CauHinh.cua(loai).banKinhSan();
	}

	/** Phần sân rộng hơn số chung: các tầm đo cố định nới theo đúng chừng đó. */
	private int rongThem() {
		return Math.max(0, banKinh() - CauHinh.banKinhSan);
	}

	/** Số tick báo trước tối thiểu của mọi đòn. */
	int baoItNhat() {
		return CongTac.bat("boss15.khung") ? BAO_KHUNG : Mau.BAO_IT_NHAT;
	}

	void ghiBao(int bao) {
		if (baoDau < 0) baoDau = baoNgan = bao;
		else baoNgan = Math.min(baoNgan, bao);
	}

	/** Có người chết hẳn: chết trong sân thì vào sổ Lì Đòn, bất kể vì gì. */
	void nguoiChet(ServerPlayer p) {
		if (!xong && !sucRaid && gan(p)) suc.chet(p);
		if (!xong && gan(p)) tqNga(p);
		if (!xong && loiMoi() && !p.isSpectator() && !p.isCreative() && gan(p)) gucNga(p, true);
		if (!xong && luatVang() && p.level() == w && p.position().distanceTo(nha) < banKinh()) ghiDanh(p.getUUID());
	}

	// ---------- Luật vắng người (công tắc boss15.vang) ----------
	/** Boss raid (và mọi thứ gọi qua RaidApi) giữ cách cũ. */
	boolean luatVang() {
		return !raid && CongTac.bat("boss15.vang");
	}

	/** Đã có người vào trận; gop còn trong sổ sau khi bật lại server, vaoTran thì không. */
	private boolean daVao() {
		return !vaoTran.isEmpty() || !gop.isEmpty();
	}

	private void ghiDanh(UUID u) {
		vaoTran.put(u, w.getServer().getTickCount());
	}

	/** Còn ai chưa rời sân: người đang gục vẫn là chưa rời. */
	private boolean conNguoi() {
		return w.players().stream().anyMatch(p -> conSinhTon(p) && p.level() == w && p.position().distanceTo(nha) < banKinh() + 24);
	}

	/** Thêm tick vắng vào đồng hồ; hết hạn thì đặt lại cả trận. */
	private void demVang(int tick) {
		if (conNguoi()) {
			if (!CauHinh.vangCongDon) vangTong = 0;
			return;
		}
		vangTong += tick;
		if (vangTong >= CauHinh.datLaiSauGiay * 20) datLai();
	}

	/** Mỗi nửa giây: ghi người vào trận, lần đầu có người thì tìm bệ và mọc cột. */
	private void nhipVang() {
		if (!luatVang()) {
			vaoTran.clear();
			vangTong = 0;
			return;
		}
		for (ServerPlayer p : w.players()) if (conSinhTon(p) && p.level() == w && p.position().distanceTo(nha) < banKinh()) ghiDanh(p.getUUID());
		if (daTimBe || vaoTran.isEmpty()) return;
		daTimBe = true;
		be = BeBoss.tim(w, nha, banKinh());
		if (be == null) DqBoss.LOG.warn("[Boss] tran {}: quanh san khong co cho lam be hoi sinh", loai.ma);
		else BeBoss.moc(w, nha, be, loai.ten);
	}

	/** Trận mới: đầy máu, giai đoạn 1, sân sạch, không còn ai trong sổ vào trận. Thời gian bỏ đi tính lại từ đầu. */
	void datLai() {
		ghiThua();
		noiBoChay();
		xep.xoa();
		tung.clear();
		donDinh.clear();
		gucDem.clear();
		daNga.clear();
		tqXoaCuu();
		coTruoc = Set.of();
		daRoi = daGapLai = false;
		soLanRoi = 0;
		cat();
		if (loai.laDuLieu()) DlTran.xong(this);
		donPhu();
		gop.clear();
		coMat.clear();
		vaoTran.clear();
		suc = new SucBen(CauHinh.liDon);
		gd = 1;
		nguoi = 1;
		choang = phan = batTu = demChieu = 0;
		xoaChoang();
		xoaNgauNhien();
		nghi = 60;
		chieuTruoc = chieuDang = null;
		muc = null;
		vang = vangTong = 0;
		thanh.setName(tenThanh());
		if (boss == null) choDayMau = true;
		else dayMau();
		SoTran.luu();
	}

	private void dayMau() {
		choDayMau = false;
		datMau(false);
		boss.setHealth(boss.getMaxHealth());
		mauTruoc = boss.getHealth();
		veNha();
	}

	/** Nói cả với người đã vào trận đang ở xa. */
	private void noiBoChay() {
		Set<UUID> ds = new HashSet<>(vaoTran.keySet());
		ds.addAll(gop.keySet());
		List<LoiBoss.Cau> kho = xep.chuaNoi(LoiBoss.hop(LoiBoss.boChay(loai.ma), Math.max(1, ds.size())));
		if (kho.isEmpty()) return;
		cauVua = kho.get(w.getRandom().nextInt(kho.size()));
		xep.chot(cauVua);
		noi(cauVua.chu(), ds);
	}

	/** Điểm hồi sinh thay thế cho người đã vào trận; null = dùng điểm thật. Không đụng cấu hình hồi sinh của người chơi. */
	static @Nullable TeleportTransition hoiSinh(ServerPlayer p, TeleportTransition.PostTeleportTransition sau) {
		Tran t = null;
		for (Tran x : SoTran.dang.values()) if (!x.xong && x.luatVang() && x.vaoTran.containsKey(p.getUUID()) && x.choChetThuocTran(p) && (t == null || x.vaoTran.get(p.getUUID()) > t.vaoTran.get(p.getUUID()))) t = x;
		if (t == null || t.be == null) return null;
		BlockPos o = BlockPos.containing(t.be);
		t.w.getChunk(o);
		if (!BeBoss.dungBe(t.w, o)) t.be = BeBoss.tim(t.w, t.nha, t.banKinh()); // bệ vừa bị lấp hay ngập: tìm chỗ khác
		if (t.be == null) return null;
		t.suc.mien(p, MIEN_HOI_SINH);
		return new TeleportTransition(t.w, t.be, Vec3.ZERO, Ve.yaw(t.nha.subtract(t.be)), 0, sau);
	}

	/** p còn là thực thể vừa chết: chiều và chỗ đứng của nó là chỗ chết. */
	private boolean choChetThuocTran(ServerPlayer p) {
		return p.level() == w && Math.hypot(p.getX() - nha.x, p.getZ() - nha.z) <= banKinh() + BIEN_HOI_SINH;
	}

	/** Mỗi tick bỏ ngay người vừa chết, sang chiều khác hay dịch chuyển đi, để không chiêu nào với tới họ nữa. */
	private void locGan() {
		for (ServerPlayer p : gan) if (!trongTran(p)) {
			gan = gan.stream().filter(this::trongTran).toList();
			break;
		}
		if (muc != null && !gan.contains(muc)) muc = null;
	}

	private void nuaGiay() {
		if (w.getDifficulty() == Difficulty.PEACEFUL) { // loài như golem không bị game tự xoá, nhưng người chơi thì miễn đòn
			biXoa();
			return;
		}
		vienSang(); // công tắc có thể vừa đổi giữa trận
		List<ServerPlayer> moi = new ArrayList<>();
		for (ServerPlayer p : w.players()) if (trongSan(p)) moi.add(p);
		san = moi;
		if (!sucRaid) for (ServerPlayer p : w.players()) if (conSinhTon(p) && gan(p)) suc.thay(p); // người đang gục vẫn là một người trong trận
		gan = san.stream().filter(this::trongTran).toList();
		if (muc != null && !gan.contains(muc)) muc = null;
		for (ServerPlayer p : List.copyOf(thanh.getPlayers())) if (!san.contains(p)) thanh.removePlayer(p); // bỏ trước rồi mới thêm: hồi sinh là đối tượng mới, cùng đường truyền
		san.forEach(thanh::addPlayer);
		thanh.setProgress(Math.clamp(boss.getHealth() / boss.getMaxHealth(), 0, 1));

		// môi trường và hiệu ứng không làm gì được boss
		boss.clearFire();
		boss.setTicksFrozen(0);
		boss.setAirSupply(boss.getMaxAirSupply());
		boss.setPortalCooldown(400);
		if (!boss.getActiveEffects().isEmpty()) boss.removeAllEffects();
		if (boss.isPassenger()) boss.stopRiding();
		if (boss.isLeashed()) boss.removeLeash();
		boss.setNoActionTime(0);
		// đủ công nhờ có mặt: còn sống (đang gục đợi cứu cũng tính), không treo máy, ở gần boss
		if (!raid) for (ServerPlayer p : w.players()) if (conSinhTon(p) && p.distanceTo(boss) <= GAN_CONG + rongThem() && !TreoMay.dangTreo(p)) coMat.merge(p.getUUID(), 1, Integer::sum);
		for (var x : List.of(Attributes.MAX_HEALTH, Attributes.SCALE)) { // mod khác (cấp quái, tinh anh) hay chèn thêm: bỏ, giữ nguyên tỷ lệ máu
			var a = boss.getAttribute(x);
			if (a.getModifiers().isEmpty()) continue;
			float tyLe = tyLeMau();
			a.removeModifiers();
			boss.setHealth(boss.getMaxHealth() * tyLe);
			mauTruoc = boss.getHealth();
		}
		if (loai.laDuLieu()) {
			goCapQuai(boss);
			for (Linh l : linh.values()) if (!l.m.isRemoved()) {
				l.m.addTag(THE_KHONG_CAP); // loài quái 2.0 làm lính thì vào sổ sau khi đã thả
				goCapQuai(l.m);
			}
		}
		if (boss instanceof Zombie z) z.setInWaterTime(0); // ngâm nước lâu không hoá Drowned

		for (Iterator<Linh> i = linh.values().iterator(); i.hasNext();) {
			Linh l = i.next();
			l.song -= 10;
			if (l.m instanceof Zombie z) z.setInWaterTime(0);
			if (l.song > 0 && !l.m.isRemoved()) {
				if (l.m.getTarget() == null && muc != null && !l.m.isNoAi()) nham(l.m, muc);
				continue;
			}
			i.remove();
			if (!l.m.isRemoved()) DqBoss.bien(l.m);
		}
		khienLinh = (int) linh.values().stream().filter(l -> l.khien).count();

		// rơi vực: phải thấp hẳn hơn chỗ xuất phát, vì hang sát đáy thế giới cũng là sân hợp lệ
		boolean lac = boss.position().distanceTo(nha) > banKinh() + 8 || boss.getY() < Math.min(w.getMinY() + 4, nha.y - 6);
		if (lac) veNha();

		nhipVang();
		nhipLoi();
		tqNhip();
		if (san.isEmpty()) {
			int cu = vang;
			int hoi = CauHinh.hoiMauSauGiay * 20;
			vang += 10; // không phải lúc nào cũng tròn chục (chunk gỡ nạp thì đếm từng tick) nên so theo lúc vượt mốc
			if (cu < 100 && vang >= 100) cat();
			boolean giu = luatVang() && daVao(); // đang trong luật vắng người: không hồi máu, không bỏ đi
			if (vang > hoi && !giu) hoiMau(HOI_MOI_NHIP);
			if (cu < hoi && vang >= hoi) veNha();
			if (giu) {
				demVang(10);
				return;
			}
			if (vang > CauHinh.bienMatSauGiay * 20 && !raid) {
				bao(loai.ten + " ngáp dài, chờ mãi chẳng thấy ai nên về ngủ tiếp.");
				DqBoss.bien(boss);
				ketThuc();
			}
			return;
		}
		vang = 0;
		if (!CauHinh.vangCongDon) vangTong = 0;
		if (!lac && tuoi % 20 == 1 && choang == 0 && choangTho == 0 && dang == null && batTu == 0) kiemKet();
	}

	private static Identifier rune(String ten) {
		return Identifier.fromNamespaceAndPath("runeforged", ten);
	}

	/** Lưới an toàn khi mixin chặn cấp quái không ăn, và cho lính được thả trước lúc có thẻ. Máu tối đa đổi thì giữ tỷ lệ máu. */
	static void goCapQuai(Mob m) {
		float tyLe = m.getHealth() / m.getMaxHealth();
		boolean doiMau = false;
		for (var e : CAP_QUAI.entrySet()) {
			var a = m.getAttribute(e.getKey());
			if (a == null) continue;
			for (Identifier ten : e.getValue()) doiMau |= a.removeModifier(ten) && e.getKey() == Attributes.MAX_HEALTH;
		}
		if (doiMau) m.setHealth(m.getMaxHealth() * tyLe);
	}

	private void hoiMau(float phan) {
		if (boss.getHealth() >= boss.getMaxHealth()) return;
		boss.setHealth(Math.min(boss.getMaxHealth(), boss.getHealth() + boss.getMaxHealth() * phan));
		if (boss.getHealth() >= boss.getMaxHealth()) lamLai();
	}

	/** Chunk vừa nạp lại: trả boss phần máu nó lẽ ra đã hồi trong lúc vắng người. */
	private void hoiBu() {
		hoiMau(bu);
		bu = 0;
		veNha();
		mauTruoc = boss.getHealth();
	}

	/** Đầy máu trở lại khi không còn ai: coi như trận mới. */
	private void lamLai() {
		if (loai.laDuLieu()) DlTran.xong(this);
		xoaChoang();
		xoaNgauNhien();
		gop.clear();
		coMat.clear();
		gd = 1;
		nguoi = 1;
		datMau(true);
		thanh.setName(tenThanh());
	}

	/** Báo cho người đã góp sức và người đang ở trong sân. */
	private void bao(String loi) {
		Set<ServerPlayer> ds = new HashSet<>(gan);
		for (UUID u : gop.keySet()) {
			ServerPlayer p = w.getServer().getPlayerList().getPlayer(u);
			if (p != null) ds.add(p);
		}
		for (ServerPlayer p : ds) p.sendSystemMessage(DqBoss.hien(loi, ChatFormatting.GRAY), false);
	}

	private Component tenThanh() {
		return Component.literal(loai.ten).withColor(loai.rgb).append(Component.literal(loai.soGd > 1 ? "  •  Giai đoạn " + gd + "/" + loai.soGd : "").withStyle(ChatFormatting.GRAY));
	}

	private static boolean conSinhTon(ServerPlayer p) {
		return p.isAlive() && !p.isSpectator() && !p.isCreative() && !p.isRemoved();
	}

	/** Còn đánh được. Đang gục thì như đã chết: boss không nhắm, và cả nhóm cùng gục là sân vắng người, trận không treo. */
	static boolean hopLe(ServerPlayer p) {
		return conSinhTon(p) && !Guc.dangGuc(p);
	}

	private void donHetHan() {
		donHetHan(vat);
		donHetHan(vet);
	}

	private void donHetHan(Map<Entity, Integer> so) {
		if (so.isEmpty()) return;
		for (Iterator<Map.Entry<Entity, Integer>> i = so.entrySet().iterator(); i.hasNext();) {
			var e = i.next();
			if (e.getValue() > tuoi) continue;
			i.remove();
			e.getKey().discard();
		}
	}

	private void deoTrangSuc() {
		int n = loai.trangSuc.size();
		for (int i = 0; i < n; i++) {
			var s = loai.trangSuc.get(i);
			Entity e = Ve.khoiGan(w, s.khoi(), s.lech(), s.cao(), s.co(), 360.0 * i / n, boss.position());
			SoTran.song.add(e.getUUID());
			if (w.addFreshEntity(e)) e.startRiding(boss, true, false);
			trangSuc.add(e);
		}
	}

	/** Cho vật trang trí vào thế giới, tự biến mất sau song tick. Chạm trần thì bỏ: đòn đánh không phụ thuộc nó. */
	<T extends Entity> T vat(T e, int song) {
		return them(vat, TRAN_TRANG_TRI, e, song);
	}

	/** Như vat() cho vệt báo đòn và đạn đang bay: người chơi phải thấy nên không tính chung trần với trang trí. */
	<T extends Entity> T vatBao(T e, int song) {
		return them(vet, TRAN_BAO, e, song);
	}

	private <T extends Entity> T them(Map<Entity, Integer> so, int tran, T e, int song) {
		if (xong || so.size() >= tran) return e; // trận đã xong thì không ai dọn nữa
		SoTran.song.add(e.getUUID());
		if (w.addFreshEntity(e)) so.put(e, tuoi + song);
		return e;
	}

	void boVat(Entity e) {
		vat.remove(e);
		vet.remove(e);
		SoTran.xoa(e);
	}

	// ---------- Ra chiêu ----------
	void raChieu(@Nullable Chieu c) {
		if (boss == null || gan.isEmpty()) return;
		if (muc == null) chonMuc();
		boolean tuTui = false;
		boolean saRa = false;
		if (c == null) {
			// boss bay phải thường xuyên sà xuống đất cho người cầm kiếm có cửa đánh
			boolean saXuong = loai.kieu == LoaiBoss.Kieu.BAY && demChieu % 2 == 1;
			if (luatNgauNhien()) {
				c = saXuong ? loai.chieu.get(1) : rutTui();
				if (c == null) return;
				tuTui = !saXuong;
				saRa = saXuong;
			} else {
				List<Chieu> chon = new ArrayList<>();
				for (Chieu x : loai.chieu) if (x.gd() <= gd && x != chieuTruoc) chon.add(x);
				if (chon.isEmpty()) return;
				c = chon.get(rnd.nextInt(chon.size()));
				if (saXuong) c = loai.chieu.get(1);
			}
		}
		if (tuTui && loai.doiChieu != null) c = loai.doiChieu.apply(this, c);
		if (loai.chieuPha != null && !saRa) c = loai.chieuPha.apply(this, c);
		if (uuTien != null) {
			if (uuTienChieu > 0 && gan.contains(uuTien)) {
				muc = uuTien;
				doiMuc = 160;
				uuTienChieu--;
			} else uuTien = null;
		}
		if (luatNgauNhien()) hatChieu = rnd.nextInt(1 << 30);
		demChieu++;
		if (choGia > 0) choGia--;
		giaThat = tuTui || saRa ? thuGia(c) : null;
		if (giaThat != null && saRa) demChieu--; // nhử cú sà xuống thì lượt kế vẫn phải sà thật
		moChieu(c);
		if (giaThat == null) chayChieu(c);
		else dang = dienGia(giaDon);
	}

	/** Phần người chơi thấy khi một chiêu bắt đầu, thật hay giả đều như nhau. */
	private void moChieu(Chieu c) {
		chieuTruoc = c;
		chieuDang = c;
		tDang = 0;
		tTrung = -1;
		soTrung = 0;
		baoDau = baoNgan = -1;
		boolean ngat = c.ngat() > 0 && tuoi - lucNgat >= CACH_NGAT;
		for (ServerPlayer p : gan) p.sendOverlayMessage(Component.literal("⚠ " + tenBao(c.ten(), ngat, ngat ? Noi.vai.vai(p) : "")).withStyle(ChatFormatting.BOLD).withColor(loai.rgb));
		vungTay();
	}

	/** Tên chiêu trên màn hình của một người: ai mang vai ngắt được thì biết chiêu nào đáng xông vào. */
	static String tenBao(String ten, boolean ngat, String vai) {
		return ngat && VAI_NGAT.equals(vai) ? ten + " (ngắt được)" : ten;
	}

	private void chayChieu(Chieu c) {
		tqRaChieu(c);
		chieuGay = c;
		dang = c.tao().apply(this);
		chieuGay = null;
	}

	// ---------- Đòn giả (công tắc boss15.ngaunhien) ----------
	/** Chiêu thật sẽ đi sau nếu chiêu vừa rút được đem ra nhử; null là ra bình thường. */
	private @Nullable Chieu thuGia(Chieu c) {
		LoaiBoss.DonGia g = loai.donGia;
		if (g != null && !c.ten().equals(g.chieuGia())) g = loai.donGiaThem.stream().filter(x -> c.ten().equals(x.chieuGia())).findFirst().orElse(null);
		else if (g != null) { // cùng một chiêu bị giả mà có nhiều chiêu thật: bốc một
			List<LoaiBoss.DonGia> cung = new ArrayList<>(List.of(g));
			loai.donGiaThem.stream().filter(x -> c.ten().equals(x.chieuGia())).forEach(cung::add);
			if (cung.size() > 1) g = cung.get(rnd.nextInt(cung.size()));
		}
		if (g == null || gd < 2 || choGia > 0 || !c.ten().equals(g.chieuGia())) return null;
		Chieu that = null;
		for (Chieu x : loai.chieu) if (x.gd() <= gd && x.ten().equals(g.chieuThat())) that = x;
		if (that == null) return null; // chiêu thật chưa mở ở giai đoạn này
		double tiLe = nhuThu >= 0 ? nhuThu : Math.clamp(Math.max(tinhKhi().cua(loai).nhu(), loai.nhuThem == null ? 0 : loai.nhuThem.applyAsDouble(this, c)), 0, TRAN_NHU);
		if (rnd.nextDouble() >= tiLe) return null;
		choGia = CACH_GIA;
		giaDon = g;
		return that;
	}

	/** Chỉ vẽ dấu hiệu: trong lúc vẽ thì danh() không gây sát thương. */
	private Chieu.Dien dienGia(LoaiBoss.DonGia g) {
		BiConsumer<Tran, Integer> ve = g.ve();
		return t -> {
			dangVeGia = true;
			try {
				ve.accept(this, t);
			} finally {
				dangVeGia = false;
			}
			return t + 1 < g.tick();
		};
	}

	/** Hết dấu hiệu giả: ra chiêu thật với báo trước đủ như thường. */
	private void raThat() {
		Chieu that = giaThat;
		giaThat = null;
		hatChieu = giaDon.dangThat() >= 0 ? giaDon.dangThat() : rnd.nextInt(1 << 30);
		moChieu(that);
		chayChieu(that);
	}

	// ---------- Ghi mẫu thói quen (công tắc thoiquen) ----------
	private static boolean tqBat() {
		return CongTac.bat("thoiquen");
	}

	private void tqRaChieu(Chieu c) {
		tqChot(true); // chiêu trước còn việc nền thì chốt luôn
		if (!tqBat()) return;
		tqChieu = c;
		tqBoss = boss.position();
		double tong = 0;
		for (int i = 0; i < gan.size(); i++) {
			ServerPlayer p = gan.get(i);
			tqCo.add(p.getUUID());
			tqMat.put(p, p.position());
			tqCho.put(p, p.position());
			ThoiQuen.ghi(p.getUUID(), "khoang_cach", p.distanceTo(boss) < 8 ? "gan" : "xa");
			for (int j = 0; j < i; j++) tong += p.distanceTo(gan.get(j));
		}
		int cap = gan.size() * (gan.size() - 1) / 2;
		if (cap > 0) ThoiQuen.ghiNhom(ThoiQuen.DOI_HINH, tong / cap < 6 ? "chum" : "tan");
	}

	/** Chiêu đang theo dõi có vùng trúng: gọi từ chỗ quét người trong vùng. */
	void tqVung() {
		if (tqChieu != null && chieuGay == tqChieu) tqCoVung = true;
	}

	/** Chiêu chạm p, kể cả khi khiên chặn hết; hỏi trước lúc gây sát thương vì đòn có thể đánh rớt khiên. */
	void tqCham(ServerPlayer p) {
		if (tqChieu == null || chieuGay != tqChieu) return;
		tqCoVung = true;
		if (tqCham.add(p) && p.isBlocking()) tqKhien.put(p, p.getTicksUsingItem());
	}

	private void tqTrung() {
		if (tqChieu != null && chieuGay == tqChieu) tqHuongNe();
	}

	/** Giá trị do_ne của một người sau một chiêu; null là không ghi. doi: độ dời ngang từ lúc ra chiêu. */
	static @Nullable String tqPhanLoai(boolean cham, boolean khien, int daGio, boolean coVung, double doi) {
		if (cham) return khien ? daGio > TQ_KHIEN_SOM ? "khien_som" : "khien_muon" : null;
		return coVung && doi >= 1.5 ? "ne" : null;
	}

	/** Độ dời ngang từ lúc ra chiêu, theo phía của người chơi khi quay mặt về boss; mỗi chiêu đo một lần. */
	private void tqHuongNe() {
		for (var e : tqCho.entrySet()) {
			ServerPlayer p = e.getKey();
			if (!trongSan(p)) continue;
			Vec3 doi = p.position().subtract(e.getValue()).horizontal();
			if (doi.length() < 1.5) continue;
			Vec3 truoc = tqBoss.subtract(e.getValue()).horizontal().normalize();
			ThoiQuen.ghi(p.getUUID(), "huong_ne", huongDoi(doi, truoc));
		}
		tqCho.clear();
	}

	/** Hướng của độ dời ngang theo phía người chơi khi quay mặt về boss (truoc). */
	static String huongDoi(Vec3 doi, Vec3 truoc) {
		double doc = doi.dot(truoc);
		double ngang = doi.z * truoc.x - doi.x * truoc.z; // dương là bên phải
		return Math.abs(doc) > Math.abs(ngang) ? doc > 0 ? "ap_vao" : "lui" : ngang > 0 ? "phai" : "trai";
	}

	/** tronVen: chiêu chạy hết thì mới xét né; bị cắt ngang thì chỉ ghi người đã đỡ khiên. */
	private void tqChot(boolean tronVen) {
		if (tqChieu == null) return;
		if (tqBat()) {
			if (tronVen) tqHuongNe();
			for (var e : tqMat.entrySet()) {
				ServerPlayer p = e.getKey();
				String x = tqPhanLoai(tqCham.contains(p), tqKhien.containsKey(p), tqKhien.getOrDefault(p, 0), tronVen && tqCoVung && trongSan(p), p.position().subtract(e.getValue()).horizontalDistance());
				if (x != null) ThoiQuen.ghi(p.getUUID(), "do_ne", x);
			}
		}
		tqChieu = null;
		tqMat.clear();
		tqCham.clear();
		tqKhien.clear();
		tqCoVung = false;
		tqCho.clear();
	}

	void tqNga(ServerPlayer p) {
		if (loai.khiNga != null) loai.khiNga.accept(this, p);
		if (tqGuc == null && tqCo.contains(p.getUUID()) && (!p.isAlive() || Guc.dangGuc(p))) tqGuc = p.getUUID();
		if (tqBat() && Guc.dangGuc(p) && tqDaGuc.add(p.getUUID()))
			for (ServerPlayer q : gan) if (q != p && trongTran(q)) tqCuu.add(new TqCuu(q, p.position(), q.position().distanceTo(p.position()), tuoi + TQ_CUU_SAU));
	}

	/** Đến hạn thì chấm theo chỗ người gục nằm lúc ngã, dù họ đã dậy hay chết. */
	private void tqChamCuu() {
		for (var i = tqCuu.iterator(); i.hasNext();) {
			TqCuu c = i.next();
			if (tuoi < c.han) continue;
			i.remove();
			if (c.p.isRemoved() || c.p.level() != w) continue;
			double xa = c.p.position().distanceTo(c.guc);
			ThoiQuen.ghi(c.p.getUUID(), "cuu_ngay", c.truoc - xa >= 4 || xa <= 3 ? "co" : "khong");
		}
	}

	private void tqNhip() {
		if (!tqBat()) return;
		for (ServerPlayer p : san) if (p.position().distanceTo(nha) < banKinh()) tqCo.add(p.getUUID());
		for (ServerPlayer p : w.players()) {
			if (!Guc.dangGuc(p)) tqDaGuc.remove(p.getUUID());
			if (gan(p)) tqNga(p);
		}
	}

	/** Server tắt không phải là hết trận. */
	private void tqKetTran() {
		if (!SoTran.dangTat()) ThoiQuen.ghiTran(tqCo, tqGuc, tqDanh);
		tqCo.clear();
		tqGuc = tqDanh = null;
		tqXoaCuu();
	}

	private void tqXoaCuu() {
		tqDaGuc.clear();
		tqCuu.clear();
	}

	// ---------- Ngẫu nhiên có kiểm soát (công tắc boss15.ngaunhien) ----------
	private boolean luatNgauNhien() {
		return CongTac.bat("boss15.ngaunhien");
	}

	private @Nullable Chieu rutTui() {
		List<Chieu> dung = new ArrayList<>();
		for (Chieu x : loai.chieu) if (x.gd() <= gd) dung.add(x);
		// boss bay đã ra chiêu sà xuống xen kẽ: túi chỉ giữ các chiêu còn lại, kẻo nó ra ba lần liền
		if (loai.kieu == LoaiBoss.Kieu.BAY && dung.size() > 1) dung.remove(loai.chieu.get(1));
		if (dung.isEmpty()) return null;
		Map<String, Integer> bang = tinhKhi().cua(loai).trongSo();
		return tui.rut(dung, x -> bang == null ? 2 : bang.getOrDefault(x.ten(), 2), rnd);
	}

	/** Tính khí của trận, bốc ở lần hỏi đầu; null khi công tắc tắt. */
	@Nullable TinhKhi tinhKhi() {
		if (!luatNgauNhien()) return null;
		if (tinhKhi == null) tinhKhi = TinhKhi.values()[rnd.nextInt(TinhKhi.values().length)];
		return tinhKhi;
	}

	int nghiSauChieu() {
		int goc = (int) ((loai.nghi - 12 * (gd - 1)) / heToc);
		if (!luatNgauNhien()) return goc;
		double he = tinhKhi().cua(loai).heNghi() * (0.8 + 0.4 * rnd.nextDouble());
		return (int) Math.round(goc * Math.clamp(he, 0.7, 1.3));
	}

	/** Dạng của chiêu đang ra, trong [0, soDang); cùng một chiêu thì luôn cùng số. */
	int bienThe(int soDang) {
		return luatNgauNhien() && soDang > 1 ? (epBienThe >= 0 ? epBienThe : hatChieu) % soDang : 0;
	}

	private void xoaNgauNhien() {
		tui.xoa();
		tinhKhi = null;
		choGia = 0;
		rieng = null;
		uuTien = null;
	}

	/** Cắt chiêu đang ra. */
	void cat() {
		tqChot(false);
		if (dang != null) dang.dut();
		dang = null;
		goVongBao();
		giaThat = null;
		huyVung();
		an(false);
	}

	/** Có người ngắt chiêu đang ra: chỉ được trong lúc còn báo trước, với chiêu cho phép, và không dồn dập. Trả true khi đã cắt. */
	boolean ngatChieu() {
		if (xong || dang == null || chieuDang == null || !ngatDuoc(chieuDang.ngat(), tDang, tuoi - lucNgat)) return false;
		lucNgat = tuoi;
		cat();
		nghi = Math.max(nghi, NGHI_NGAT);
		return true;
	}

	/** han: số tick đầu của chiêu còn cắt được, 0 là không bao giờ; daQua: số tick từ lần ngắt trước. */
	static boolean ngatDuoc(int han, int tick, int daQua) {
		return tick < han && daQua >= CACH_NGAT;
	}

	void nen(Chieu.Dien d) {
		nen.add(new Nen(d, chieuGay));
	}

	/** Việc nền không thuộc chiêu nào (vật nằm lại sân): không giữ mẫu thói quen của chiêu. */
	void nenRieng(Chieu.Dien d) {
		nen.add(new Nen(d, null));
	}

	/** Bám p, không bị đổi mục tiêu ngay giữa chiêu. */
	void bamMuc(ServerPlayer p) {
		muc = p;
		doiMuc = 160;
	}

	boolean ranh() {
		return dang == null && nen.isEmpty();
	}

	/** Đứng sững, ăn đòn đau thêm 50 %. Công tắc boss15.choang: kẹp thời lượng; đang miễn thì chỉ được khoảng thở. */
	void choang(int tick, String loi) {
		xinChoang(tick, loi, luatChoang());
	}

	/** Trả false khi yêu cầu bị bỏ qua (đang choáng, hoặc đang thở vì miễn choáng). */
	private boolean xinChoang(int tick, String loi, boolean khung) {
		if (khung) {
			if (choang > 0 || choangTho > 0 && !thoThuong) return false;
			if (mienChoang > 0) {
				moTho(CauHinh.choangTho, false);
				baoChoang(loai.ten + " gượng được! Chỉ kịp thở " + CauHinh.choangTho / 20 + " giây.");
				return true;
			}
			tick = Math.clamp(tick, CauHinh.choangItNhat, CauHinh.choangNhieuNhat);
			choangKhung = true;
			choangDaCong = 0;
		} else choangKhung = false;
		choang = tick;
		choangTho = 0;
		thoThuong = choangPha = false;
		Ve.am(w, boss.position(), SoundEvents.RAVAGER_STUNNED, 1.5, 0.8);
		baoChoang(loi);
		return true;
	}

	// ---------- Khoảng thở và cách phá riêng (công tắc boss15.pha) ----------
	/** Boss dữ liệu con nào cũng có cách phá, nên luật này luôn bật với chúng; công tắc chỉ dành cho boss gốc. */
	private boolean luatPha() {
		return loai.laDuLieu() || CongTac.bat("boss15.pha");
	}

	/** Cửa chung của mọi khoảng thở. */
	private void moTho(int tick, boolean thuong) {
		choangTho = tick;
		thoThuong = thuong;
		if (luatPha()) Ve.am(w, boss.position(), SoundEvents.PLAYER_BREATH, 2, 0.5);
	}

	/** Lệnh tới từ ngoài đoạn mã của chiêu đang ra thì cắt chiêu đó: để nó chạy tiếp sau khi hình báo đã tắt là đánh lén. */
	private void catTuNgoai() {
		if (dang != null && chieuGay != chieuDang) cat();
	}

	/** Boss đứng yên tick (kẹp 60-120), không ra chiêu, không chém, không cộng sát thương. Đang choáng hay đang thở thì bỏ qua. */
	boolean tho(int tick, @Nullable String loiPhu) {
		if (!luatPha() || xong || boss == null || choang > 0 || choangTho > 0) return false;
		catTuNgoai();
		moTho(Math.clamp(tick, THO_IT_NHAT, THO_NHIEU_NHAT), true);
		huyVung();
		dung();
		if (loiPhu != null) noiPhu(XepLoi.Muc.THO, List.of(LoiBoss.c(loiPhu)));
		return true;
	}

	/** Cửa duy nhất để cách phá riêng gây choáng. Trả true khi boss choáng, hoặc (đang miễn) được khoảng thở. */
	boolean pha(int tickChoang, String loiManHinh, @Nullable String loiBoss) {
		if (!luatPha() || xong || boss == null || !xinChoang(tickChoang, loiManHinh, true)) return false; // cách phá riêng luôn theo luật khung
		catTuNgoai();
		choangPha = choang > 0;
		noiPhu(XepLoi.Muc.PHA, loiBoss != null ? List.of(LoiBoss.c(loiBoss)) : LoiMoi.phu(loai).pha());
		return true;
	}

	/** Chiêu vừa kết thúc bình thường: boss có khai khoảng thở sau nó thì thở. */
	private void thoSau(Chieu c) {
		for (LoaiBoss.KhoangTho k : loai.khoangTho) {
			if (!k.chieu().equals(c.ten()) || k.bienThe() >= 0 && bienThe(k.soDang()) != k.bienThe()) continue;
			if (tho(k.tick() + thoThem(), k.loiPhu()) && k.dau() != null) k.dau().accept(this);
			return;
		}
	}

	/** Số tick khoảng thở dài thêm theo tính khí của trận. */
	int thoThem() {
		TinhKhi k = loai.thoThem.isEmpty() ? null : tinhKhi();
		return k == null ? 0 : loai.thoThem.getOrDefault(k, 0);
	}

	void nhamUuTien(ServerPlayer p, int soChieu) {
		uuTien = p;
		uuTienChieu = soChieu;
	}

	private void baoChoang(String loi) {
		for (ServerPlayer p : gan) p.sendOverlayMessage(Component.literal(loi).withStyle(ChatFormatting.YELLOW));
	}

	private boolean luatChoang() {
		return CongTac.bat("boss15.choang");
	}

	private void hetChoang() {
		if (choangKhung) mienChoang = CauHinh.choangMien;
		choangKhung = false;
		if (choangPha) noiPhu(LoiPhu.HET_CHOANG);
		choangPha = false;
	}

	void xoaChoang() {
		if (choangKhung) choang = 0;
		choangKhung = false;
		choangTho = mienChoang = 0;
		thoThuong = choangPha = false;
		choangDaCong = 0;
	}

	boolean dangChoang() {
		return choang > 0;
	}

	void phanDon(int tick) {
		phan = tick;
		phanTruoc = false;
	}

	/** Khiên chỉ che nửa trước thân: đứng sau lưng thì đánh được. */
	void phanDonTruoc(int tick) {
		phanDon(tick);
		phanTruoc = true;
	}

	private boolean sauLung(ServerPlayer p) {
		return p.position().subtract(boss.position()).dot(Vec3.directionFromRotation(0, boss.yBodyRot)) < 0;
	}

	/** Lặn mất (thu nhỏ, bất tử) rồi hiện lại. */
	void an(boolean an) {
		if (dangAn == an || boss == null) return;
		dangAn = an;
		dat(boss, Attributes.SCALE, an ? 0.0625 : loai.co);
		boss.setCustomNameVisible(!an);
		vienSang();
		trangSuc.forEach(SoTran::xoa);
		trangSuc.clear();
		if (!an) return;
		dung();
	}

	boolean dangAn() {
		return dangAn;
	}

	// ---------- Đi lại ----------
	private void chonMuc() {
		ServerPlayer giu = mucEp(VaiThietVe.nguoiGiuMat(boss), muc, dang != null, gan);
		if (giu != null) {
			if (muc != giu || dang == null) doiMuc = 20; // hết bị giữ thì một giây sau boss chọn lại
			muc = giu;
			return;
		}
		if (muc != null && hopLe(muc) && muc.level() == w && --doiMuc > 0) return;
		doiMuc = 160;
		if (gan.isEmpty()) {
			muc = null;
			return;
		}
		ServerPlayer rieng = loai.mucRieng == null ? null : loai.mucRieng.apply(this);
		if (rieng != null) {
			muc = rieng;
			return;
		}
		// phần lớn nhắm người gần nhất, thỉnh thoảng đổi sang người bất kỳ để ai cũng phải để ý
		if (rnd.nextInt(3) == 0) muc = gan.get(rnd.nextInt(gan.size()));
		else muc = gan.stream().min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(boss))).orElse(null);
	}

	/**
	 * Người đang giữ mặt boss (vai Thiết Vệ), nếu boss phải nghe theo. Chiêu đã báo nhắm người khác thì đánh xong người ấy rồi mới quay sang;
	 * chiêu đang nhắm chính người giữ, hoặc không còn nhắm ai, thì vẫn nghe theo để boss không bỏ đi giữa chiêu.
	 */
	static <T> @Nullable T mucEp(@Nullable T giu, @Nullable T muc, boolean dangRaChieu, List<T> gan) {
		if (giu == null || !gan.contains(giu)) return null;
		return !dangRaChieu || muc == null || muc == giu ? giu : null;
	}

	double tamDanh() {
		return tamDanh(boss.getBbWidth());
	}

	static double tamDanh(float rong) {
		return rong / 2 + 2.4;
	}

	/** Dịch tới cách mục tiêu bao xa (tính từ giữa thân), boc trong [0, 1). Boss dữ liệu luôn đứng trong tầm đánh của nó; boss gốc giữ khoảng cũ. */
	static double xaDich(float rong, double boc, boolean duLieu) {
		return rong / 2 + 1 + boc * (duLieu ? 1.2 : 2.5);
	}

	private double xaNgang(Entity e) {
		return Math.hypot(e.getX() - boss.getX(), e.getZ() - boss.getZ());
	}

	private boolean voiToi(ServerPlayer p) {
		double cao = p.getY() - boss.getY();
		return xaNgang(p) < tamDanh() && cao > -2.5 && cao < boss.getBbHeight() + 0.8;
	}

	void dung() {
		boss.getNavigation().stop();
		if (loai.kieu != LoaiBoss.Kieu.BO) da = da.scale(0.7);
	}

	private void diLai() {
		if (phaiDungYen()) { // đi bộ, bay hay bơi đều dời từ hàm này
			dung();
			return;
		}
		switch (loai.kieu) {
			case BO -> {
				boss.getLookControl().setLookAt(muc, 30, 30);
				if (loai.dungGiua != null && loai.dungGiua.test(this)) {
					if (Math.hypot(boss.getX() - nha.x, boss.getZ() - nha.z) < 1.5) boss.getNavigation().stop();
					else if (tuoi % 5 == 0) boss.getNavigation().moveTo(nha.x, nha.y, nha.z, 1);
				} else if (voiToi(muc) && xaNgang(muc) < tamDanh() * 0.7) boss.getNavigation().stop();
				else if (tuoi % 5 == 0) boss.getNavigation().moveTo(muc, 1);
			}
			case BAY -> {
				double g = tuoi * 0.03;
				Vec3 d = muc.position().add(Math.cos(g) * 8, 6.5 + Math.sin(tuoi * 0.07), Math.sin(g) * 8);
				if (loai.doiLuon != null) d = loai.doiLuon.apply(this, d);
				luot(d, 0.42);
				nhinVe(muc.position());
			}
			case BOI -> {
				if (!voiToi(muc)) luot(muc.position().add(0, -0.5, 0), 0.26);
				else da = da.scale(0.6);
				nhinVe(muc.position());
			}
		}
	}

	/** Bay hoặc bơi về phía d; quái NoAI nên tự dời lấy, vẫn va chạm khối. Vài chiêu cũng dùng để kéo boss đi bộ áp sát người: tới mép vực thì đứng lại. */
	void luot(Vec3 d, double toc) {
		Vec3 v = d.subtract(boss.position());
		v = v.length() < 1 ? v.scale(toc) : v.normalize().scale(toc);
		da = da.lerp(v, 0.2);
		if (loai.kieu == LoaiBoss.Kieu.BOI && !Ve.nuoc(w, boss.position().add(da.x * 2, da.y * 2 + boss.getBbHeight() * 0.7, da.z * 2))) da = new Vec3(da.x * 0.3, Math.min(da.y, -0.05), da.z * 0.3);
		if (Mau.toiMep(this, da.horizontal().normalize(), da.horizontalDistance())) {
			da = Vec3.ZERO;
			return;
		}
		boss.move(MoverType.SELF, da);
	}

	private void roiXuong() {
		double y = Ve.san(w, boss.getX(), boss.getY(), boss.getZ());
		if (boss.getY() - y > 0.05 || !Ve.ran(w, boss.getX(), boss.getY() - 0.1, boss.getZ())) boss.move(MoverType.SELF, new Vec3(0, -Math.min(0.6, Math.max(0.1, boss.getY() - y)), 0));
	}

	void nhinVe(Vec3 d) {
		Vec3 v = d.subtract(boss.position());
		float y = Ve.yaw(v);
		boss.setYRot(y);
		boss.setYBodyRot(y);
		boss.setYHeadRot(y);
		boss.setXRot((float) -Math.toDegrees(Math.atan2(v.y, v.horizontalDistance())) * 0.6f);
	}

	/** Công tắc boss15.khung: vung trước BAO_CHEM tick, hết vung mới đo tầm. Nhịp tính từ lúc bắt đầu vung. */
	private void chem() {
		if (mocChem != null) mocChem.run();
		if (xong) return;
		boolean khung = CongTac.bat("boss15.khung");
		if (!khung || khongChem) huyVung();
		if (vung > 0) {
			if (--vung > 0) {
				if (vung % 6 == 0) veVung();
				return;
			}
			ServerPlayer p = chemMuc;
			chemMuc = null;
			lucChem = tuoi;
			chemTrung(p != null && voiToi(p) ? p : null);
			return;
		}
		if (hoiDon > 0 || khongChem || !voiToi(muc)) return;
		hoiDon = loai.nhipChem;
		if (!khung) {
			chemTrung(muc);
			return;
		}
		vung = BAO_CHEM;
		chemMuc = muc;
		lucVung = tuoi;
		hatChem = luatNgauNhien() ? rnd.nextInt(2) : 0;
		vungTay();
		Ve.am(w, boss.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1.5, 0.5);
		veVung();
	}

	/** p null là chém hụt. */
	void chemTrung(@Nullable ServerPlayer p) {
		vungTay();
		Ve.am(w, boss.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.6);
		if (p == null) return;
		Mob than = boss; // đòn có thể dội lại và kết thúc trận ngay trong lúc đánh
		than.addTag(THE_CHEM);
		try {
			danh(p, loai.chem, chemPhep);
		} finally {
			than.removeTag(THE_CHEM);
		}
	}

	/** Vệt ở phía sẽ chém. */
	private void veVung() {
		Vec3 huong = chemMuc.position().subtract(boss.position()).horizontal().normalize();
		Ve.duong(w, Ve.bui(loai.rgb, 1.2), bung(), bung().add(huong.scale(tamDanh())), 0.4);
	}

	private void huyVung() {
		vung = 0;
		chemMuc = null;
	}

	/** Dạng của nhát chém đang vung: 0 bổ thẳng, 1 phạt ngang. Hiện hai dạng đánh như nhau. */
	int bienTheChem() {
		return hatChem;
	}

	void vungTay() {
		boss.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		if (loai.phatSo4) w.broadcastEntityEvent(boss, (byte) 4);
	}

	// ---------- Chống mẹo ----------
	/** Cách phá đang bắt boss đứng yên cho người chơi làm việc của họ: Im Lặng đang nghe, hoặc Lộ Lõi đang mở. */
	private boolean phaiDungYen() {
		return dangNghe || CpLoLoi.dangMo(this);
	}

	private void kiemKet() {
		if (muc == null) return;
		if (phaiDungYen()) { // đứng yên là luật của cách phá, không phải bị kẹt
			ket = 0;
			choCu = boss.position();
			return;
		}
		boolean bo = loai.kieu == LoaiBoss.Kieu.BO;
		boolean thay = boss.hasLineOfSight(muc);
		boolean yen = boss.position().distanceTo(choCu) <= 1.2;
		choCu = boss.position();
		// kẹt cứng: lún trong khối, hoặc rảnh mà đứng im không với tới ai
		boolean cung = boss.isInWall() || bo && boss.isUnderWater() || yen && !(thay && voiToi(muc));
		// con bay, con bơi trong lồng rộng vẫn lượn được nhưng không thấy ai
		if (!cung && (bo || thay)) {
			ket = 0;
			return;
		}
		if (++ket < 3) return;
		ket = 1;
		batKe(cung);
	}

	/** Chỗ trống sát mục tiêu mà boss đứng (bay, bơi) được; thay = phải nhìn thấy mục tiêu từ đó. */
	private @Nullable Vec3 choGan(ServerPlayer p, boolean thay) {
		for (int i = 0; i < 24; i++) {
			double g = rnd.nextDouble() * Math.PI * 2;
			double r = xaDich(boss.getBbWidth(), rnd.nextDouble(), loai.laDuLieu());
			Vec3 c = p.position().add(Math.cos(g) * r, 0.5, Math.sin(g) * r);
			switch (loai.kieu) {
				case BO -> {
					c = Ve.tren(w, c);
					if (Math.abs(c.y - p.getY()) >= 2.5 || !trong(c) || !Ve.ran(w, c.x, c.y - 0.1, c.z)) continue; // phải có sàn, không hiện giữa trời
				}
				case BAY -> c = c.add(0, 3 + rnd.nextDouble() * 4, 0);
				case BOI -> c = c.add(0, rnd.nextDouble() * 4 - 3, 0);
			}
			if (loai.kieu != LoaiBoss.Kieu.BO && (!Ve.nap(w, c.x, c.z) || !DiaDiem.duCho(w, loai, c))) continue;
			if (!thay || w.clip(new ClipContext(c.add(0, boss.getEyeHeight(), 0), p.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss)).getType() == HitResult.Type.MISS) return c;
		}
		return null;
	}

	/** Không tới được mục tiêu (đứng cột, xây tường, nhốt boss): dịch tới sát bên, hết chỗ thì giật người đó xuống. */
	void batKe(boolean cung) {
		ServerPlayer p = muc;
		if (p == null) return;
		Vec3 toi = choGan(p, loai.kieu != LoaiBoss.Kieu.BO);
		if (toi == null && !cung) return; // chỉ là người chơi nấp kín: chiêu vẫn với tới, không cần lôi ra
		nghi = Math.max(nghi, 24); // đừng tung chiêu mới trước khi thoát ra
		if (toi != null) {
			nen(t -> {
				if (phaiDungYen()) return false; // cách phá vừa mở trong lúc đang báo: thôi dịch
				if (t < 18) {
					if (t % 3 == 0) {
						Ve.hat(w, ParticleTypes.LARGE_SMOKE, toi.add(0, 0.3, 0), 6, 0.5, 0.02);
						Ve.vong(w, Ve.bui(loai.rgb, 1.4), toi, 1.4);
					}
					if (t == 0) Ve.am(w, toi, SoundEvents.ENDERMAN_TELEPORT, 1, 0.6);
					return true;
				}
				if (dang == null && boss != null && trong(toi) && (muc == null || muc.position().distanceTo(toi) < 24)) dich(toi);
				return false;
			});
			return;
		}
		for (ServerPlayer x : gan) if (x == p) x.sendOverlayMessage(Component.literal("Trốn kỹ thế? " + loai.ten + " lôi bạn ra đây!").withStyle(ChatFormatting.RED));
		int bao = Math.max(baoItNhat(), 20);
		nen(t -> {
			if (!trongTran(p)) return false;
			if (t < bao) {
				if (t % 4 == 0) Ve.duong(w, Ve.bui(loai.rgb, 1.2), dinh(), p.position().add(0, 1, 0), 0.6);
				if (t == 0) Ve.vo(w, p.position(), Blocks.IRON_BARS, 1.5, 0.6);
				return true;
			}
			danh(p, loai.chem * 0.6, true);
			Vec3 v = boss.position().subtract(p.position());
			day(p, v.normalize().scale(Math.min(1.6, 0.4 + v.length() * 0.12)).add(0, 0.35, 0));
			return false;
		});
	}

	/** Đủ chỗ cho cả thân boss ở c không. */
	boolean trong(Vec3 c) {
		AABB b = loai.than.getDimensions().scale((float) loai.co).makeBoundingBox(c).deflate(0.05).move(0, 0.06, 0);
		return Ve.nap(w, c.x, c.z) && w.noBlockCollision(boss, b);
	}

	void dich(Vec3 c) {
		Ve.hat(w, ParticleTypes.POOF, boss.position().add(0, 1, 0), 20, 0.6, 0.05);
		boss.teleportTo(c.x, c.y, c.z);
		boss.getNavigation().stop();
		Ve.hat(w, ParticleTypes.POOF, c.add(0, 1, 0), 20, 0.6, 0.05);
	}

	void veNha() {
		cat();
		if (!Ve.nap(w, nha.x, nha.z)) return;
		dich(loai.laDuLieu() ? GiuThan.choVe(nha, this::choDung, this::veDuoc) : nha);
		boss.fallDistance = 0;
		if (!loai.laDuLieu()) return;
		boss.setDeltaMovement(Vec3.ZERO); // còn đà rơi hay đà bị đẩy thì về tới nơi lại trượt đi tiếp
		da = Vec3.ZERO;
	}

	/** c đón được boss về: đủ chỗ cho thân, còn sàn dưới chân (bể thì còn nước). Giữa sân bị đào thủng mà vẫn thả vào đó thì boss rơi rồi về mãi. */
	private boolean veDuoc(Vec3 c) {
		return trong(c) && switch (loai.kieu) {
			case BO -> Ve.dungDuoc(w, c);
			case BAY -> true;
			case BOI -> Ve.nuoc(w, c);
		};
	}

	/** Điểm mà thân này đứng, bay hay bơi được, ngay trên hoặc dưới c; null là không có. */
	private @Nullable Vec3 choDung(Vec3 c) {
		return switch (loai.kieu) {
			case BO -> {
				Vec3 x = Ve.tren(w, c);
				yield Ve.dungDuoc(w, x) ? x : null;
			}
			case BAY -> c.add(0, 3, 0);
			case BOI -> Ve.nuoc(w, c) ? c : null;
		};
	}

	// ---------- Đánh người ----------
	Vec3 dinh() {
		return boss.position().add(0, boss.getBbHeight(), 0);
	}

	Vec3 bung() {
		return boss.position().add(0, boss.getBbHeight() * 0.6, 0);
	}

	/** Người trong vòng tròn mặt đất (dưới nước là hình cầu). */
	List<ServerPlayer> trong(Vec3 c, double r) {
		tqVung();
		List<ServerPlayer> ra = new ArrayList<>();
		for (ServerPlayer p : gan) {
			if (!trongTran(p)) continue;
			double dy = p.getY() - c.y;
			boolean o = loai.kieu == LoaiBoss.Kieu.BOI ? p.position().add(0, 0.9, 0).distanceTo(c) < r + 0.6
				: Math.hypot(p.getX() - c.x, p.getZ() - c.z) < r + 0.25 && dy > -2.5 && dy < 3.6;
			if (o) ra.add(p);
		}
		return ra;
	}

	boolean danh(ServerPlayer p, double st, boolean phep) {
		if (dangVeGia || !trongTran(p)) return false;
		float luc = luc(st);
		if (thanKhongDon) phep = true;
		else if (phep && st >= CauHinh.donManhTu && CongTac.bat("boss15.khung")) phep = false; // đòn mạnh thì giáp phải có tác dụng
		if (!phep) dat(boss, Attributes.ATTACK_DAMAGE, luc); // MCEndgame tính đòn đánh thường theo chỉ số của quái, bỏ qua con số truyền vào
		DamageSource s = phep ? w.damageSources().indirectMagic(boss, boss) : w.damageSources().mobAttack(boss);
		if (tTrung < 0) tTrung = tDang;
		soTrung++;
		tqCham(p);
		if (loai.laDuLieu()) DlTran.sapDanh();
		boolean trung = p.hurtServer(w, s, luc);
		if (loai.laDuLieu()) DlTran.dinh(this, p, trung);
		if (trung) {
			tqTrung();
			dinhDon(p, false);
		}
		return trung;
	}

	/**
	 * Sân làm người đứng sai chỗ mất đúng st máu (trước phù phép và thuốc đỡ). Không phải một đòn của boss: không tính là trúng chiêu, không báo
	 * cho cách phá, boss không có lời. Nguồn không có kẻ đánh nên độ Khó, hệ số trận, luật đánh một mình và chỉ số của boss đều không nhân vào.
	 */
	boolean danhNen(ServerPlayer p, double st) {
		if (dangVeGia || !trongTran(p)) return false;
		return p.hurtServer(w, w.damageSources().magic(), (float) st);
	}

	/** Sát thương thật của một đòn có số gốc st trong trận này. */
	private float luc(double st) {
		return (float) (st * heSt * CauHinh.heSoSatThuong * CauHinh.cua(loai).satThuong());
	}

	/** Đẩy người chơi; vận tốc của họ do máy họ giữ nên phải gửi gói riêng. */
	static void day(ServerPlayer p, Vec3 v) {
		if (p.isPassenger()) p.stopRiding();
		p.setDeltaMovement(v);
		p.connection.send(new ClientboundSetEntityMotionPacket(p.getId(), v));
	}

	// ---------- Ăn đòn ----------
	/** Người chơi đứng sau đòn này (tính cả thú nuôi), null nếu là môi trường hoặc quái khác. */
	static @Nullable ServerPlayer nguoiDanh(DamageSource s) {
		Entity e = s.getEntity();
		if (e instanceof OwnableEntity o && o.getOwner() instanceof ServerPlayer p) return p;
		return e instanceof ServerPlayer p ? p : null;
	}

	boolean choDanh(DamageSource s, float st) {
		if (s.is(DamageTypes.GENERIC_KILL)) return true;
		ServerPlayer p = nguoiDanh(s);
		if (p == null || boss == null) return false;
		if (batTu > 0 || dangAn) return false;
		if (p.level() != w || p.distanceTo(boss) > CauHinh.tamDanhXa) {
			p.sendOverlayMessage(Component.literal("Xa quá, đòn của bạn chỉ làm " + loai.ten + " ngứa lưng. Lại gần đi!").withStyle(ChatFormatting.GRAY));
			return false;
		}
		if (khienLinh > 0) {
			p.sendOverlayMessage(Component.literal("Còn quái hộ vệ thì " + loai.ten + " không hề hấn gì!").withStyle(ChatFormatting.YELLOW));
			Ve.hat(w, ParticleTypes.ENCHANTED_HIT, bung(), 8, 0.6, 0.1);
			return false;
		}
		if (phan > 0 && !(phanTruoc && sauLung(p))) {
			soDonPhan++;
			Ve.am(w, boss.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 2, 0.6);
			Ve.duong(w, ParticleTypes.END_ROD, bung(), p.position().add(0, 1, 0), 0.7);
			if (p.hurtServer(w, w.damageSources().thorns(boss), (float) Math.min(st * 0.5, 14))) dinhDon(p, true);
			return false;
		}
		mauTruoc = boss.getHealth();
		return true;
	}

	void sauDon(DamageSource s) {
		if (boss == null || xong) return;
		float nhan = Math.max(0, mauTruoc - boss.getHealth()); // đo chênh lệch thật vì mod khác có thể đổi số giữa chừng
		float toiDa = boss.getMaxHealth();
		float tran = (float) (toiDa * CauHinh.tranMoiDon);
		float hieu = Math.min(nhan, tran);
		float mau = boss.getHealth() + (nhan - hieu);
		if (choang > 0) {
			float them = Math.min(hieu * 0.5f, Math.max(0, mau - 1));
			if (choangKhung) {
				them = Math.min(them, Math.max(0, (float) (toiDa * CauHinh.choangTran) - choangDaCong));
				choangDaCong += them;
			}
			mau -= them;
			hieu += them;
		}
		ghi(s, hieu);
		boolean qua = gd < loai.soGd && mau <= toiDa * loai.nguong(gd);
		boss.setHealth(qua ? toiDa * loai.nguong(gd) : Math.min(toiDa, mau));
		themNguoi();
		if (qua) doiGiaiDoan();
		if (loai.laDuLieu() && !baoDanh(s, hieu)) return;
		mauTruoc = boss.getHealth();
		sapThua();
	}

	/** Đòn này đáng lẽ giết boss. Trả false nếu còn giai đoạn hoặc đòn quá mạnh so với trần. */
	boolean choChet(DamageSource s) {
		if (s.is(DamageTypes.GENERIC_KILL) || boss == null || xong) return true;
		float toiDa = boss.getMaxHealth();
		float tran = (float) (toiDa * CauHinh.tranMoiDon);
		float an = Math.min(tran, mauTruoc); // themNguoi() có thể đổi mauTruoc
		if (gd < loai.soGd && mauTruoc - tran <= toiDa * loai.nguong(gd)) {
			ghi(s, Math.min(tran, mauTruoc));
			boss.setHealth(toiDa * loai.nguong(gd));
			themNguoi();
			doiGiaiDoan();
		} else if (mauTruoc > tran) {
			ghi(s, tran);
			boss.setHealth(mauTruoc - tran);
			themNguoi();
		} else {
			ghi(s, mauTruoc);
			return true;
		}
		if (loai.laDuLieu() && !baoDanh(s, an)) return false;
		mauTruoc = boss.getHealth();
		sapThua();
		return false;
	}

	/** Boss dữ liệu: cho cách phá biết boss vừa mất st máu. Gọi sau khi máu đã chốt; false là trận hết ngay trong lúc báo. */
	private boolean baoDanh(DamageSource s, float st) {
		DlTran.danh(this, s, st);
		return !xong && boss != null;
	}

	private void ghi(DamageSource s, float st) {
		ServerPlayer p = nguoiDanh(s);
		if (p == null) return;
		SucBen.danhTrung(boss, s); // đòn bị chặn ở giai đoạn hay trần thì sự kiện AFTER_DAMAGE không chắc có
		gop.merge(p.getUUID(), st, Float::sum);
		if (tqBat()) {
			tqCo.add(p.getUUID());
			if (tqDanh == null) tqDanh = p.getUUID();
		}
		if (luatVang()) ghiDanh(p.getUUID());
		if (loai.khiTrung != null) loai.khiTrung.accept(p);
	}

	/** Có người mới vào đánh: máu tối đa và máu còn lại cùng tăng, giữ nguyên tỷ lệ. Gọi sau khi đã trừ máu của đòn vừa rồi. */
	private void themNguoi() {
		nguoi = Math.max(nguoi, Math.min(CauHinh.nguoiToiDa, gop.size()));
		if (Math.abs(heNguoi() - heDaDat) > 1e-9) datMau(true); // đông thêm, hoặc người từng hạ vào sau: giữ nguyên tỷ lệ máu
	}

	private void doiGiaiDoan() {
		cat();
		gd++;
		if (choang > 0) hetChoang(); // choáng bị cắt vì đổi giai đoạn vẫn tính là đã choáng
		choang = choangTho = 0;
		tui.napLai();
		phan = 0;
		batTu = 50;
		nghi = 20;
		thanh.setName(tenThanh());
		noiLuc(Math.min(gd - 1, loai.loi.size() - 2));
		Ve.am(w, boss.position(), loai.tiengGam, 3, 0.7);
		Ve.hat(w, ParticleTypes.EXPLOSION, bung(), 6, 1.2, 0);
		for (int i = 1; i <= 3; i++) Ve.vong(w, Ve.bui(loai.rgb, 2.5), boss.position(), i * 1.8);
		for (ServerPlayer p : trong(boss.position(), 6)) {
			Vec3 v = p.position().subtract(boss.position()).horizontal();
			day(p, (v.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : v.normalize()).scale(0.9).add(0, 0.35, 0));
		}
		if (loai.laDuLieu()) DlTran.sangGd(this, gd);
		SoTran.luu();
	}

	/** Câu vừa bốc và dòng chat vừa phát, giữ lại cho bộ tự kiểm. */
	LoiBoss.@Nullable Cau cauVua;
	@Nullable Component loiVua;

	/** Bốc một câu hợp số người trong kho của thời điểm {@code luc} rồi nói. */
	void noiLuc(int luc) {
		int so = Math.max(1, (int) w.players().stream().filter(p -> hopLe(p) && p.position().distanceTo(nha) < banKinh()).count());
		List<LoiBoss.Cau> kho = LoiBoss.hop(loai.loi.get(luc), so);
		if (luc == 0 && loiMoi() && luatNgauNhien()) {
			List<LoiBoss.Cau> hopTinhKhi = LoiBoss.hop(LoiMoi.phu(loai).raMat().getOrDefault(tinhKhi(), List.of()), so);
			if (!hopTinhKhi.isEmpty()) kho = hopTinhKhi;
		}
		String ten = luc != 0 || loai.tenRaMat == null || !loiMoi() ? null : loai.tenRaMat.apply(this);
		if (luc == 0 && ten == null) kho = kho.stream().filter(x -> !x.chu().contains("{ten}")).toList();
		if (kho.isEmpty()) return;
		List<LoiBoss.Cau> moi = xep.chuaNoi(kho);
		if (!moi.isEmpty()) kho = moi; // câu chốt không bao giờ bị chặn
		cauVua = kho.get(w.getRandom().nextInt(kho.size()));
		xep.chot(cauVua);
		String chu = cauVua.chu().replace("{so}", Integer.toString(so));
		noi(ten == null ? chu : chu.replace("{ten}", ten));
	}

	void noi(String loi) {
		noi(loi, Set.of());
	}

	/** them: người được nghe dù đứng xa sân. */
	void noi(String loi, Set<UUID> them) {
		LoiBoss.Dung d = LoiBoss.dung(loi, loai.mauLoi, loai.mauNhan);
		Component c = Component.literal("[" + loai.ten + "] ").withStyle(x -> x.withColor(loai.rgb).withBold(true).withInsertion(DqBoss.DAU_HIEN)).append(d.chat());
		loiVua = c;
		xep.daNoiLuc(w.getServer().getTickCount());
		Set<ServerPlayer> nghe = new java.util.LinkedHashSet<>();
		for (ServerPlayer p : w.players()) if (p.position().distanceTo(nha) < 80 + rongThem() || them.contains(p.getUUID())) nghe.add(p);
		for (UUID u : them) {
			ServerPlayer p = w.getServer().getPlayerList().getPlayer(u);
			if (p != null) nghe.add(p);
		}
		for (ServerPlayer p : nghe) {
			p.sendSystemMessage(c, false);
			if (d.tieuDe() != null) p.connection.send(new ClientboundSetTitleTextPacket(d.tieuDe()));
		}
	}

	// ---------- Lời thoại mới (công tắc boss15.loi) ----------
	/** Boss raid (và mọi thứ gọi qua RaidApi) chỉ nói ba thời điểm cũ: raid đã ồn sẵn. */
	boolean loiMoi() {
		return !raid && CongTac.bat("boss15.loi");
	}

	/** Cửa cho mọi câu không phải câu chốt, kể cả hệ khác (Lời Đoán, bị phá, khoảng thở): xếp hàng tới cuối tick. */
	void muonNoi(XepLoi.Muc muc, List<LoiBoss.Cau> kho, int soNguoi, XepLoi.Ca ca, Set<UUID> them) {
		xepCau(muc, kho, soNguoi, ca, them, w.getRandom());
	}

	private void xepCau(XepLoi.Muc muc, List<LoiBoss.Cau> kho, int soNguoi, XepLoi.Ca ca, Set<UUID> them, RandomSource r) {
		if (xong || !loiMoi()) return;
		ca.nguoiTung = Math.max(1, tung.size());
		xep.muon(muc, kho, Math.max(1, soNguoi), ca, them, r);
	}

	/** Lời phụ lấy từ kho riêng của boss (LoiMoi.phu). */
	enum LoiPhu { PHA, HET_CHOANG, PHA_HUT, DOAN_SAI, THO }

	void noiPhu(LoiPhu loaiLoi) {
		LoiMoi.Phu k = LoiMoi.phu(loai);
		switch (loaiLoi) {
			case PHA -> noiPhu(XepLoi.Muc.PHA, k.pha());
			case HET_CHOANG -> noiPhu(XepLoi.Muc.PHA, k.hetChoang());
			case PHA_HUT -> noiPhu(XepLoi.Muc.PHA, k.phaHut());
			case DOAN_SAI -> noiPhu(XepLoi.Muc.DOAN, k.doanSai());
			case THO -> noiPhu(XepLoi.Muc.THO, k.tho());
		}
	}

	private void noiPhu(XepLoi.Muc muc, List<LoiBoss.Cau> kho) {
		xepCau(muc, kho, coMatSan().size(), new XepLoi.Ca(), Set.of(), rnd);
	}

	/** Lời Đoán: một câu hợp khoá, giá trị và số người, điền {ten} {so}; không có câu hợp thì im. */
	void noiDoan(ServerPlayer nguoiBiDoan, String khoa, String giaTri, long so) {
		int n = Math.clamp(so, 0, Integer.MAX_VALUE);
		List<LoiBoss.Cau> kho = LoiMoi.phu(loai).doan().stream()
				.filter(x -> x.khoa().equals(khoa) && (x.giaTri() == null || x.giaTri().equals(giaTri)))
				.map(x -> x.cau().so(ca -> n))
				.toList();
		xepCau(XepLoi.Muc.DOAN, kho, coMatSan().size(), caCua(nguoiBiDoan), Set.of(), rnd);
	}

	/** Đoán thói quen với trần riêng của boss; rỗng khi công tắc thoiquen tắt, chưa đủ mẫu hoặc không trúng xác suất. */
	Optional<String> doan(ServerPlayer p, String khoa) {
		if (epDoan) return ThoiQuen.thuoc(p.getUUID(), khoa);
		return ThoiQuen.doan(rnd, p.getUUID(), khoa, Math.clamp(gd >= 2 && loai.tranDoanGd2 >= 0 ? loai.tranDoanGd2 : loai.tranDoan, 0, TRAN_DOAN));
	}

	/** Một quyết định của chiêu chỉ bốc một lần: chọn một người trong gan đã thuộc khoa (và hợp điều kiện) rồi đoán cho riêng người đó. */
	Optional<Map.Entry<ServerPlayer, String>> doanMot(String khoa, BiPredicate<ServerPlayer, String> hop) {
		List<ServerPlayer> ds = gan.stream().filter(p -> ThoiQuen.thuoc(p.getUUID(), khoa).filter(v -> hop.test(p, v)).isPresent()).toList();
		if (ds.isEmpty()) return Optional.empty();
		ServerPlayer p = ds.get(rnd.nextInt(ds.size()));
		return doan(p, khoa).map(v -> Map.entry(p, v));
	}

	private void noiCho() {
		XepLoi.Cho x = xep.lay(w.getServer().getTickCount());
		if (x == null) return;
		cauVua = x.cau();
		noi(x.chu(), x.them());
	}

	/** Người chưa rời sân, kể cả đang gục. */
	private List<ServerPlayer> coMatSan() {
		return w.players().stream().filter(p -> conSinhTon(p) && p.level() == w && p.position().distanceTo(nha) < banKinh() + 24).toList();
	}

	private static XepLoi.Ca caCua(ServerPlayer p) {
		XepLoi.Ca ca = new XepLoi.Ca();
		ca.ai = p.getUUID();
		ca.ten = p.getGameProfile().name();
		return ca;
	}

	private void dinhDon(ServerPlayer p, boolean phanLai) {
		int n = donDinh.merge(p.getUUID(), 1, Integer::sum);
		tqNga(p);
		if (!loiMoi() || !p.isAlive()) return; // chết hẳn thì nguoiChet lo
		if (Guc.dangGuc(p)) {
			gucNga(p, false);
			return;
		}
		XepLoi.Ca ca = caCua(p);
		ca.trung = n;
		ca.phan = phanLai;
		ca.chieu = phanLai || chieuGay == null ? null : chieuGay.ten();
		muonNoi(XepLoi.Muc.DINH, LoiMoi.cua(loai).dinh(), coMatSan().size(), ca, Set.of());
	}

	private void gucNga(ServerPlayer p, boolean chet) {
		if (!daNga.add(p.getUUID())) return;
		tung.add(p.getUUID());
		gucDem.merge(p.getUUID(), 1, Integer::sum);
		List<ServerPlayer> co = coMatSan();
		XepLoi.Ca ca = caCua(p);
		ca.doDuoc = !chet;
		muonNoi(XepLoi.Muc.GUC, LoiMoi.cua(loai).guc(), co.size() + (co.contains(p) ? 0 : 1), ca, Set.of(p.getUUID()));
	}

	private void sapThua() {
		if (xong || boss == null || xep.daSapThua || !loiMoi() || tyLeMau() >= CauHinh.sapThua) return;
		XepLoi.Ca ca = new XepLoi.Ca(); // {ten} ở đây là người gây sát thương nhiều nhất
		gop.entrySet().stream().max(Map.Entry.comparingByValue()).ifPresent(e -> {
			ServerPlayer p = w.getServer().getPlayerList().getPlayer(e.getKey());
			if (p == null) p = w.players().stream().filter(x -> x.getUUID().equals(e.getKey())).findFirst().orElse(null);
			if (p == null) return;
			ca.ai = e.getKey();
			ca.ten = p.getGameProfile().name();
		});
		muonNoi(XepLoi.Muc.SAP_THUA, LoiMoi.cua(loai).thua(), coMatSan().size(), ca, Set.of());
	}

	/** Mỗi nửa giây: ai gục, cả nhóm vừa rời, vừa quay lại hay gặp lại sau trận thua. */
	private void nhipLoi() {
		if (!loiMoi()) return;
		List<ServerPlayer> co = coMatSan();
		for (ServerPlayer p : co) {
			if (p.position().distanceTo(nha) < banKinh()) tung.add(p.getUUID());
			if (Guc.dangGuc(p)) gucNga(p, false);
			else daNga.remove(p.getUUID());
		}
		if (!co.isEmpty()) {
			if (daRoi) {
				daRoi = false;
				quayLai(co, false);
			} else if (!daGapLai && tuoi >= GAP_LAI) quayLai(co, true);
			coTruoc = co.stream().map(ServerPlayer::getUUID).collect(java.util.stream.Collectors.toSet());
			return;
		}
		if (coTruoc.isEmpty()) return;
		// chết sạch thì không phải bỏ chạy
		boolean chay = w.getServer().getPlayerList().getPlayers().stream().anyMatch(p -> p.isAlive() && coTruoc.contains(p.getUUID()))
				|| coTruoc.stream().anyMatch(u -> w.getPlayerByUUID(u) instanceof ServerPlayer p && p.isAlive());
		if (chay) {
			daRoi = true;
			soLanRoi++;
			lucRoi = w.getServer().getTickCount();
			XepLoi.Ca ca = new XepLoi.Ca();
			ca.soLanRoi = soLanRoi;
			muonNoi(XepLoi.Muc.ROI, LoiMoi.cua(loai).roi(), coTruoc.size(), ca, coTruoc);
		}
		coTruoc = Set.of();
	}

	/** gapLai: người của trận thua trước tới; ngược lại là quay lại trong chính trận này (không có dữ liệu "trận trước"). */
	private void quayLai(List<ServerPlayer> co, boolean gapLai) {
		XepLoi.Thua cu = gapLai ? THUA.get(loai.ma) : null;
		ServerPlayer ai = co.getFirst();
		if (gapLai) {
			if (cu == null) return;
			List<ServerPlayer> quen = co.stream().filter(p -> cu.nguoi().contains(p.getUUID())).toList();
			if (quen.isEmpty()) return;
			ai = quen.stream().filter(p -> p.getUUID().equals(cu.gucDau())).findFirst().orElse(quen.getFirst());
			daGapLai = true;
		}
		int vangTick = w.getServer().getTickCount() - (cu == null ? lucRoi : cu.luc());
		XepLoi.Ca ca = caCua(ai);
		ca.truoc = cu;
		ca.coMat = co.stream().map(ServerPlayer::getUUID).collect(java.util.stream.Collectors.toSet());
		ca.namPhut = vangTick <= 5 * 60 * 20;
		ca.vangGiay = vangTick / 20;
		muonNoi(XepLoi.Muc.VE, LoiMoi.cua(loai).ve(), co.size(), ca, Set.of());
	}

	/** Trận kết thúc hay đặt lại mà boss còn sống: nhớ lại để lần sau nhắc. */
	private void ghiThua() {
		if (!loiMoi() || gop.isEmpty() && gucDem.isEmpty()) return;
		Set<UUID> ds = new HashSet<>(tung);
		ds.addAll(gop.keySet());
		THUA.put(loai.ma, new XepLoi.Thua(ds, new LinkedHashMap<>(gucDem), Math.round(tyLeMau() * 100), w.getServer().getTickCount()));
	}

	void khiChet(DamageSource s) {
		if (xong) return;
		THUA.remove(loai.ma);
		Vec3 c = boss.position();
		noiLuc(loai.loi.size() - 1);
		Ve.am(w, c, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 2, 1);
		Ve.am(w, c, SoundEvents.LIGHTNING_BOLT_THUNDER, 2, 0.6);
		Ve.hat(w, ParticleTypes.TOTEM_OF_UNDYING, c.add(0, 1.5, 0), 120, 1, 0.5);
		Ve.hat(w, ParticleTypes.EXPLOSION_EMITTER, c.add(0, 1, 0), 1, 0, 0);
		biHa = true;
		Set<UUID> cong = new HashSet<>(); // đủ công: từ 3 % sát thương, hoặc có mặt đủ 60 giây (boss trong raid chỉ tính sát thương)
		gop.forEach((u, st) -> {
			if (st >= boss.getMaxHealth() * 0.03f) cong.add(u);
		});
		if (!raid && CongTac.bat("g10")) coMat.forEach((u, n) -> {
			if (n >= DU_CO_MAT) cong.add(u);
		});
		Set<UUID> duoc = new HashSet<>(cong);
		ServerPlayer cuoi = nguoiDanh(s);
		if (cuoi != null) duoc.add(cuoi.getUUID()); // người ra đòn cuối vẫn có phần, nhưng không tính là "đủ công"
		Mob xac = boss;
		ketThuc();
		if (khongQua) PhanThuong.baoHa(loai, w, duoc);
		else PhanThuong.trao(loai, w, xac.position(), duoc, cong, raid);
		if (khiHa != null) khiHa.run();
	}

	// ---------- Quái phụ ----------
	/** Gọi một quái phụ. khiChet nhận chỗ nó gục. */
	@Nullable Mob goi(EntityType<? extends Mob> loaiLinh, String ten, Vec3 c, double mau, double st, int song, boolean khien, Consumer<Mob> mac, @Nullable Consumer<Vec3> khiChet) {
		if (linh.size() >= 8) return null;
		Mob m = (Mob) Ve.tao(w, loaiLinh, "{DeathLootTable:\"minecraft:empty\",PersistenceRequired:1b,CanPickUpLoot:0b,IsImmuneToZombification:1b,Tags:[\"" + DqBoss.LINH + "\"]}", c, rnd.nextFloat() * 360);
		if (loai.laDuLieu()) m.addTag(THE_KHONG_CAP); // phải có trước lúc thả: Runeforged gắn cấp ngay khi con quái vào thế giới
		if (m instanceof Ravager) m.addTag(THE_KHONG_GOLEM);
		dat(m, Attributes.MAX_HEALTH, mau);
		dat(m, Attributes.ATTACK_DAMAGE, st * heSt * CauHinh.heSoSatThuong * CauHinh.cua(loai).satThuong());
		dat(m, Attributes.FOLLOW_RANGE, 48);
		dat(m, Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0);
		m.setCustomName(Component.literal(ten).withColor(loai.rgb));
		mac.accept(m);
		m.setHealth(m.getMaxHealth());
		m.skipDropExperience();
		SoTran.song.add(m.getUUID());
		if (!w.addFreshEntity(m)) return null;
		if (muc != null && !m.isNoAi()) nham(m, muc);
		linh.put(m.getUUID(), new Linh(m, song, khien, khiChet));
		if (khien) khienLinh++;
		Ve.hat(w, ParticleTypes.POOF, c.add(0, 0.8, 0), 15, 0.4, 0.05);
		return m;
	}

	/** Họ piglin đọc mục tiêu từ bộ nhớ não, setTarget không ăn thua. */
	private static void nham(Mob m, ServerPlayer p) {
		m.setTarget(p);
		if (m instanceof AbstractPiglin) m.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, p);
	}

	void linhChet(Mob m) {
		Linh l = linh.remove(m.getUUID());
		if (l == null) return;
		khienLinh = (int) linh.values().stream().filter(x -> x.khien).count();
		if (l.khiChet != null) l.khiChet.accept(m.position());
	}

	int soTrangSuc() {
		return trangSuc.size();
	}

	int soVat() {
		return vat.size() + vet.size();
	}

	int soBao() {
		return vet.size();
	}

	int soThanh() {
		return thanh.getPlayers().size();
	}

	float tyLeMau() {
		return boss == null ? 0 : boss.getHealth() / boss.getMaxHealth();
	}

	static boolean conSong(LivingEntity e) {
		return e.isAlive() && !e.isRemoved();
	}
}
