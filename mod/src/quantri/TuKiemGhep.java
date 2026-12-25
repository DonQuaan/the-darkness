package quantri;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import dqchung.CongTac;
import dqchung.NgayChoi;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * Tự kiểm chỗ ghép năm phần: hai người khác bậc đánh chung một con quái, người thường đổi giáp qua màn hình, tắt từng công tắc rồi bật lại.
 * Chỉ trên server thử: lệnh console quantri-tukiem-ghep, kết quả ở log, dòng [TuKiem]. "/nha khi đang có raid" cần người chơi trong danh sách
 * nên thử bằng người giả Carpet, không nằm ở đây.
 */
final class TuKiemGhep {
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final BlockPos CHO = new BlockPos(8, 250, -40);
	private static boolean dangCho;
	private static int dat;
	private static int hong;

	private final MinecraftServer s;
	private final ServerLevel w;

	private TuKiemGhep(MinecraftServer s) {
		this.s = s;
		this.w = s.overworld();
	}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		if (!BAT) return;
		d.register(Commands.literal("quantri-tukiem-ghep").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
			if (c.getSource().getEntity() != null) return 0;
			c.getSource().getServer().overworld().setChunkForced(CHO.getX() >> 4, CHO.getZ() >> 4, true);
			dangCho = true;
			c.getSource().sendSuccess(() -> Component.literal("da hen gio, xem log [TuKiem]"), false);
			return 1;
		}));
		ServerTickEvents.END_SERVER_TICK.register(sv -> {
			if (!dangCho || !sv.overworld().isPositionEntityTicking(CHO)) return;
			dangCho = false;
			new TuKiemGhep(sv).chay();
		});
	}

	private static final class Nguoi extends FakePlayer {
		final List<String> tin = new ArrayList<>();

		Nguoi(ServerLevel w, String ten) {
			super(w, new GameProfile(UUID.randomUUID(), ten));
			setPos(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 0.5);
			getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(8); // MCEndgame lấy sức đánh từ chỉ số, không từ số truyền vào
		}

		void hoiDon() {
			attackStrengthTicker = 1000;
		}

		@Override
		public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
			return false;
		}

		@Override
		public void sendSystemMessage(Component c) {
			tin.add(c.getString());
		}
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		Bridge.LOG.info("[TuKiem] {} ghep {}: {}", ok ? "DAT " : "HONG", ten, thay);
	}

	@SuppressWarnings("unchecked")
	private static <T> T rieng(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return (T) f.get(null);
	}

	private static void ngay(Nguoi p, int n) throws Exception {
		TuKiemGhep.<Map<UUID, Integer>>rieng(NgayChoi.class, "SO").put(p.getUUID(), n);
	}

	private void chay() {
		dat = 0;
		hong = 0;
		List<String> khoa = new ArrayList<>();
		try {
			khoa.addAll(rieng(CongTac.class, "KHOA"));
		} catch (Exception e) {
			hong++;
			Bridge.LOG.error("[TuKiem] HONG ghep: khong doc duoc danh sach cong tac", e);
		}
		kiem("/congtac co du khoa cua quantri", khoa.containsAll(List.of("g2", "g4.nha", "g4.quaylai", "g7", "g8", "g8.tui", "g11.loc", "g12")), khoa);
		Map<String, Boolean> cu = new java.util.LinkedHashMap<>();
		khoa.forEach(k -> cu.put(k, CongTac.bat(k)));
		khoa.forEach(k -> CongTac.dat(k, true));
		try {
			khacBac();
			doiGiap();
			congTac(khoa);
		} catch (Throwable e) {
			hong++;
			Bridge.LOG.error("[TuKiem] HONG ghep: nem loi", e);
		} finally {
			cu.forEach(CongTac::dat);
			DoKho.epBac(0);
			VungBaoVe.docNha(VungBaoVe.tepNha(s));
			VungBaoVe.gop();
			w.getEntities((Entity) null, new AABB(CHO).inflate(30), e -> !(e instanceof Player)).forEach(Entity::discard);
			w.setBlock(CHO, Blocks.AIR.defaultBlockState(), 2);
			w.setChunkForced(CHO.getX() >> 4, CHO.getZ() >> 4, false);
		}
		Bridge.LOG.info("[TuKiem] XONG ghep: {} dat, {} HONG", dat, hong);
	}

	// ---------- Hai bậc, một con quái ----------
	private static float mat(ServerLevel w, LivingEntity nan, DamageSource nguon) {
		nan.setHealth(nan.getMaxHealth());
		nan.damageCooldownTime = 0; // đánh liền trong một tick: bỏ quãng miễn đòn
		if (nguon.getEntity() instanceof Nguoi ke) ke.hoiDon();
		float truoc = nan.getHealth();
		nan.hurtServer(w, nguon, 8);
		return truoc - nan.getHealth();
	}

	private void khacBac() throws Exception {
		Nguoi moi = new Nguoi(w, "MoiToi"), cu = new Nguoi(w, "NguoiCu");
		ngay(moi, 0);
		ngay(cu, 999);
		DoKho.epBacTheGioi(10);
		Mob q = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
		q.setPos(CHO.getX() + 2.5, CHO.getY() + 1, CHO.getZ() + 0.5);
		q.setNoAi(true);
		w.addFreshEntity(q);
		q.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
		q.getAttribute(Attributes.ARMOR).setBaseValue(0); // giáp làm tỉ lệ không còn thẳng
		var nguon = w.damageSources();
		float a = mat(w, q, nguon.playerAttack(moi)), b = mat(w, q, nguon.playerAttack(cu));
		kiem("cung mot con quai: nguoi bac 10 danh yeu di 25 %", a > 0 && Math.abs(b / a - 0.75) < 0.01, a + " / " + b);
		float c = mat(w, moi, nguon.mobAttack(q)), d = mat(w, cu, nguon.mobAttack(q));
		kiem("cung mot con quai: no danh nguoi bac 10 dau gap 1,4", c > 0 && Math.abs(d / c - 1.4) < 0.01, c + " / " + d);
		CongTac.dat("g8", false);
		float e = mat(w, q, nguon.playerAttack(moi)), f = mat(w, q, nguon.playerAttack(cu));
		kiem("tat g8: hai nguoi danh nhu nhau", Math.abs(e - f) < 0.001 && Math.abs(e - b) < 0.001, e + " / " + f);
		CongTac.dat("g8", true);
		kiem("bat lai g8: bac rieng tro lai, so ngay con nguyen", DoKho.bacCua(moi) == 0 && DoKho.bacCua(cu) == 10 && NgayChoi.cua(cu.getUUID()) == 999,
			DoKho.bacCua(moi) + " / " + DoKho.bacCua(cu));
		q.discard();
		ngay(moi, 0);
		ngay(cu, 0);
	}

	// ---------- Đổi giáp qua màn hình, đúng đường lệnh của người không phải op ----------
	private static ItemStack aoMoi() {
		ItemStack ao = new ItemStack(Items.IRON_CHESTPLATE);
		OKetQua.vuaCheTao(ao, List.of(new ItemStack(Items.IRON_INGOT)));
		return ao;
	}

	private static String loai(Nguoi p) {
		var ds = GiapHenXui.doc(p.getItemBySlot(EquipmentSlot.CHEST));
		return ds.size() == 1 ? ds.getFirst().loai().name() : ds.size() + " dong";
	}

	private void doiGiap() {
		Nguoi p = new Nguoi(w, "ThuongDan"), q = new Nguoi(w, "NguoiLa");
		p.setItemSlot(EquipmentSlot.CHEST, aoMoi());
		q.setItemSlot(EquipmentSlot.CHEST, aoMoi());
		kiem("nguoi gia khong phai op", LenhNguoiChoi.biHan(p), "");
		boolean mo = LenhNguoiChoi.xuLy(p, "dq giap");
		kiem("dq giap qua cua loc lenh: in man ra chat", mo && p.tin.stream().anyMatch(t -> t.contains("[Đổi sang")), p.tin);
		LenhNguoiChoi.xuLy(q, "dq bam giap CHEST.CUNG");
		kiem("chua mo man thi bam khong an", loai(q).equals("MAU") && q.tin.stream().anyMatch(t -> t.contains("Nút này cũ rồi")), loai(q) + " " + q.tin);
		CongTac.dat("g12", false);
		LenhNguoiChoi.xuLy(p, "dq bam giap CHEST.CUNG");
		kiem("tat g12: nut tren man cu vo hieu, dong giu nguyen", loai(p).equals("MAU") && !GiapHenXui.daDoi(p.getItemBySlot(EquipmentSlot.CHEST)), loai(p));
		CongTac.dat("g12", true);
		LenhNguoiChoi.xuLy(p, "dq giap");
		p.tin.clear();
		// 5 gói mỗi giây mỗi người: đã dùng 1, còn đủ cho lần bấm này
		LenhNguoiChoi.xuLy(p, "dq bam giap CHEST.CUNG");
		kiem("bat lai g12: bam doi duoc", loai(p).equals("CUNG") && GiapHenXui.daDoi(p.getItemBySlot(EquipmentSlot.CHEST)), loai(p) + " " + p.tin);
	}

	// ---------- Tắt từng công tắc rồi bật lại ----------
	/** Những gì người chơi thấy được từ phần quantri, gộp một chuỗi để so trước và sau. */
	private String thay(Nguoi p) {
		p.tin.clear();
		VungBaoVe.gop();
		DoKho.baoRieng(List.of(p));
		var diem = DiChuyen.QUAY_LAI.get(p.getUUID());
		return "quaylai=" + DiChuyen.quayLaiDuoc(p) + " bac=" + DoKho.bacCua(p) + " vung=" + VungBaoVe.cacVung("minecraft:overworld").size()
			+ " man=" + ManGiap.dung(p).json().hashCode() + " lenh=" + LenhNguoiChoi.nhac() + " tin=" + p.tin
			+ " | luu: diem=" + (diem == null ? "mat" : diem.luc()) + " ngay=" + NgayChoi.cua(p.getUUID()) + " giap=" + GiapHenXui.doc(p.getItemBySlot(EquipmentSlot.CHEST));
	}

	private void congTac(List<String> khoa) throws Exception {
		Nguoi p = new Nguoi(w, "ThuCongTac");
		ngay(p, 999);
		DoKho.epBacTheGioi(10);
		p.setItemSlot(EquipmentSlot.CHEST, aoMoi());
		DiChuyen.ghiDiem(p);
		Path tam = Files.createTempFile("vungnha", ".json");
		Files.writeString(tam, "{\"vung\":[{\"chieu\":\"minecraft:overworld\",\"tu\":[100,0,100],\"den\":[120,100,120]}]}");
		VungBaoVe.docNha(tam);
		String truoc = thay(p);
		var console = s.createCommandSourceStack();
		for (String k : khoa) {
			s.getCommands().performPrefixedCommand(console, "congtac " + k + " tat");
			boolean daTat = !CongTac.bat(k);
			String luc = thay(p);
			boolean dung = switch (k) {
				case "g4.nha" -> {
					p.tin.clear();
					DiChuyen.veNha(p);
					yield !DiChuyen.dangDi(p.getUUID()) && p.tin.stream().anyMatch(t -> t.contains("tạm tắt"));
				}
				case "g4.quaylai" -> luc.startsWith("quaylai=false");
				case "g8" -> luc.contains(" bac=10 ");
				case "g2" -> !luc.equals(truoc) && luc.substring(luc.indexOf("| luu:")).equals(truoc.substring(truoc.indexOf("| luu:")));
				case "g12" -> ManGiap.dung(p).json().contains("đang tắt");
				default -> true;
			};
			boolean giu = luc.substring(luc.indexOf("| luu:")).equals(truoc.substring(truoc.indexOf("| luu:")));
			s.getCommands().performPrefixedCommand(console, "congtac " + k + " bat");
			String sau = thay(p);
			kiem("cong tac " + k + " tat roi bat", daTat && dung && giu && CongTac.bat(k) && sau.equals(truoc), "tat=" + daTat + " dung=" + dung + " giu=" + giu + (sau.equals(truoc) ? "" : " sau: " + sau + " truoc: " + truoc));
		}
		VungBaoVe.docNha(VungBaoVe.tepNha(s));
		Files.deleteIfExists(tam);
		DiChuyen.QUAY_LAI.remove(p.getUUID());
		ngay(p, 0);
	}
}
