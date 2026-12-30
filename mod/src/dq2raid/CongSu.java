package dq2raid;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.Goi2;
import dq2nen.KhoiTam;
import dq2nen.Kho2;
import dq2nen.LopDon;
import dq2nen.Nhip2;
import dq2nen.So2;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import dqchung.Guc;
import dqchung.Khoi;
import dqchung.LenhChoi;
import dqchung.Man;
import dqchung.Nut;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Công sự của raid mới: hạ quái được điểm chung của đội, mở /congsu (hoặc trang Công sự trong Sổ) để dựng một trong sáu loại ngay trước mặt.
 * Mỗi cái có máu, quái đứng sát thì đập. Số của từng loại ở dq2/raid/cs_*.json. Điểm và công sự nằm trong Tran.nho(), hết trận là mất.
 */
public final class CongSu implements Goi2, MoRaid.Nghe {
	private static final String GOI = "raid-cong-su", TRANG = "congsu", COCHE = "cong_su_dat_trong_san";
	/** Hai công sự không được đặt gần nhau hơn chừng này. */
	static final double CACH_NHAU = 2.5;
	/** Quái đứng cách một ô của công sự trong tầm này thì đập được. */
	static final double TAM_DAP = 1.7;
	/** Khối đặc không mọc trong tầm này quanh cửa quái ra và bệ đứng dậy: con mới ra, người mới đứng dậy sẽ kẹt trong khối. */
	static final double CACH_MOC = 2;
	/** Chậm tới mức này là đứng sững (chuông đánh), không đập được gì. */
	private static final int CHOANG = 6;
	private static final int SONG_KHOI = 20 * 60 * 60 * 4;
	/** Quái đang bị đèn soi: hết hạn lúc nào, đau thêm bao nhiêu. */
	private static final Map<UUID, Soi> SOI = new HashMap<>();
	/** Phần công sự của trận đang chạy, để con hoá dạng (ngâm nước, đổi chiều) vẫn còn trong sổ. */
	private static @Nullable Kho dang;

	/** Đang trong một đòn do tháp hay bẫy tự đánh. */
	private static boolean mayDanh;

	private record Soi(int het, double he) {}

	enum Loai {
		TUONG("tuong", "cs_tuong_thap"), GAI("gai", "cs_bay_gai"), NO("no", "cs_thap_no"), CO("co", "cs_co_hoi"), CHUONG("chuong", "cs_chuong_choang"), DEN("den", "cs_den_soi");

		final String ngan, ma;

		Loai(String ngan, String ma) {
			this.ngan = ngan;
			this.ma = ma;
		}

		static @Nullable Loai cua(String ten) {
			for (Loai l : values()) if (l.ngan.equals(ten) || l.ma.equals(ten)) return l;
			return null;
		}

		@Nullable JsonObject muc() {
			JsonObject o = MoRaid.muc(ma);
			return o == null || Json2.co(o, "nhap", false) || !o.has("so") ? null : o;
		}
	}

	/** Một công sự đang đứng. */
	static final class Cai {
		final Loai loai;
		final UUID chu;
		final Vec3 cho;
		final JsonObject so;
		final int gia;
		final double toiDa;
		final List<BlockPos> o = new ArrayList<>();
		double mau;
		int ma, lanSau;

		Cai(Loai loai, UUID chu, Vec3 cho, JsonObject so) {
			this.loai = loai;
			this.chu = chu;
			this.cho = cho;
			this.so = so;
			gia = Math.max(1, Json2.nguyen(so, "gia", 10));
			toiDa = Math.max(1, Json2.so(so, "mau", 40));
			mau = toiDa;
		}

		double so(String ten, double macDinh) {
			return Json2.so(so, ten, macDinh);
		}
	}

	/** Phần công sự của một trận. */
	static final class Kho {
		int diem, dem;
		boolean nghi = true, xong;
		final List<Cai> cai = new ArrayList<>();
		final Map<UUID, Mob> quai = new HashMap<>();
	}

	// ---------- luật thuần ----------
	static Kho kho(MoRaid.Tran t) {
		return (Kho) t.nho().computeIfAbsent(GOI, k -> new Kho());
	}

	static double coche(String ten, double macDinh) {
		JsonObject o = Kho2.mot("coche", COCHE);
		return o == null || !o.has("so") ? macDinh : Json2.so(o.getAsJsonObject("so"), ten, macDinh);
	}

	/** Lý do chưa dựng được, null là dựng được. */
	static @Nullable String vuong(Kho k, int gia, Vec3 cho, int toiDa) {
		if (k.xong) return "Trận xong rồi.";
		if (k.cai.size() >= toiDa) return "Đã đủ " + toiDa + " công sự, đợi một cái vỡ rồi dựng tiếp.";
		if (k.diem < gia) return "Cần " + gia + " điểm, đội mới có " + k.diem + ". Hạ thêm quái đi.";
		for (Cai c : k.cai) if (ngang(c.cho, cho) < CACH_NHAU) return "Sát một công sự khác quá, bước sang bên rồi dựng.";
		return null;
	}

	static void mua(Kho k, Cai c) {
		k.diem -= c.gia;
		c.ma = ++k.dem;
		k.cai.add(c);
	}

	/** Trừ máu; true khi vừa vỡ (đã bỏ khỏi sổ). */
	static boolean hong(Kho k, Cai c, double st) {
		if (!(st > 0) || !k.cai.contains(c)) return false;
		c.mau -= st;
		if (c.mau > 0) return false;
		k.cai.remove(c);
		return true;
	}

	/** Sửa đầy máu tốn nửa giá tính theo phần đã mất, ít nhất 1 điểm; còn nguyên thì 0. */
	static int giaSua(int gia, double mau, double toiDa) {
		return mau >= toiDa ? 0 : Math.max(1, (int) Math.ceil(gia * (1 - mau / toiDa) / 2));
	}

	/** Lý do không sửa được, null là đã sửa. */
	static @Nullable String sua(Kho k, int ma) {
		if (k.xong || !k.nghi) return "Chỉ sửa được lúc nghỉ giữa hai đợt.";
		for (Cai c : k.cai) {
			if (c.ma != ma) continue;
			int gia = giaSua(c.gia, c.mau, c.toiDa);
			if (gia == 0) return "Công sự này còn nguyên.";
			if (k.diem < gia) return "Sửa cần " + gia + " điểm, đội mới có " + k.diem + ".";
			k.diem -= gia;
			c.mau = c.toiDa;
			return null;
		}
		return "Công sự ấy đã vỡ rồi.";
	}

	/** Hướng nhìn quy về bốn phía: 0 nam (+z), 1 tây (-x), 2 bắc (-z), 3 đông (+x). */
	static int huong(float yaw) {
		return Math.floorMod(Math.round(yaw / 90f), 4);
	}

	/** Các ô (lệch x, lệch z so với người dựng): tường chắn ngang cách 2 bước, bẫy 3x3 trước mặt, còn lại một cột. */
	static List<int[]> oDat(Loai l, float yaw, int dai) {
		int h = huong(yaw);
		int tx = h == 1 ? -1 : h == 3 ? 1 : 0, tz = h == 0 ? 1 : h == 2 ? -1 : 0;
		List<int[]> ra = new ArrayList<>();
		if (l == Loai.TUONG) {
			for (int i = -dai / 2; i <= (dai - 1) / 2; i++) ra.add(new int[] {tx * 2 + tz * i, tz * 2 + tx * i});
		} else if (l == Loai.GAI) {
			for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) ra.add(new int[] {tx * 2 + x, tz * 2 + z});
		} else ra.add(new int[] {tx * 2, tz * 2});
		return ra;
	}

	static double ngang(Vec3 a, Vec3 b) {
		return Math.hypot(a.x - b.x, a.z - b.z);
	}

	/** Con quái ở v có đập tới công sự không. */
	static boolean ke(Cai c, Vec3 v) {
		for (BlockPos o : c.o) if (Math.abs(v.y - o.getY()) <= 2 && Math.hypot(v.x - o.getX() - 0.5, v.z - o.getZ() - 0.5) <= TAM_DAP) return true;
		return false;
	}

	/** Chỉ số các con trong tầm, gần trước xa sau: con gần nhất không đánh được thì tháp chuyển sang con kế. */
	static List<Integer> theoGan(Vec3 tu, List<Vec3> ds, double tam) {
		List<Integer> ra = new ArrayList<>();
		for (int i = 0; i < ds.size(); i++) if (tu.distanceToSqr(ds.get(i)) <= tam * tam) ra.add(i);
		ra.sort(Comparator.comparingDouble(i -> tu.distanceToSqr(ds.get(i))));
		return ra;
	}

	/** Ô ở cột (x, z) có nằm sát một cửa hay một bệ trong danh sách không. */
	static boolean satMoc(List<Vec3> moc, int x, int z) {
		for (Vec3 m : moc) if (Math.hypot(m.x - x - 0.5, m.z - z - 0.5) <= CACH_MOC) return true;
		return false;
	}

	/** Phát một đòn của tháp, bẫy: đòn vẫn ghi công cho người đứng tên nhưng không phải do tay họ đánh. */
	static boolean mayDanh(BooleanSupplier don) {
		boolean cu = mayDanh;
		mayDanh = true;
		try {
			return don.getAsBoolean();
		} finally {
			mayDanh = cu;
		}
	}

	/** Luật nào tính việc tự tay đánh (chiến dịch Im Lặng) thì bỏ qua đòn lúc này. */
	static boolean dangMayDanh() {
		return mayDanh;
	}

	// ---------- vào hệ ----------
	@Override
	public void dangKy() {
		MoRaid.NGHE.add(this);
		So2.trang(TRANG, "Raid", "Công sự", "minecraft:cobblestone_wall", () -> Bat.co("raid2"), this::veTrang, this::bam);
		LenhChoi.dang("congsu", (p, a) -> {
			Loai l = a.length > 0 ? Loai.cua(a[0]) : null;
			if (l != null) dung(p, l);
			else So2.moTrang(p, TRANG);
		}, () -> Bat.co("raid2"));
		LopDon.them("raid2.cs.den", LuatDon.DOI, d -> {
			Soi s = d.nguoiDanh() && !SOI.isEmpty() ? SOI.get(d.doi().getUUID()) : null;
			return s != null && s.het > Nhip2.tick() ? s.he : 1;
		});
		ServerLivingEntityEvents.MOB_CONVERSION.register((cu, moi, kieu) -> {
			if (dang != null && dang.quai.remove(cu.getUUID()) != null) dang.quai.put(moi.getUUID(), moi);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			SOI.clear();
			dang = null;
		});
	}

	/** Quái của trận còn sống; LoiThanh dùng chung. */
	static List<Mob> quai(MoRaid.Tran t) {
		Kho k = kho(t);
		k.quai.values().removeIf(m -> !m.isAlive());
		return List.copyOf(k.quai.values());
	}

	// ---------- dựng, sửa ----------
	private static MoRaid.@Nullable Tran tranCua(ServerPlayer p) {
		MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
		return t != null && p.level() == t.w() ? t : null;
	}

	/** Ô trống nằm ngay trên mặt đất, tìm từ cao hơn 2 xuống thấp hơn 4; null khi không có hay chunk chưa nạp. */
	static @Nullable BlockPos san(ServerLevel w, BlockPos gan) {
		if (!w.isLoaded(gan)) return null;
		for (int dy = 2; dy >= -4; dy--) {
			BlockPos o = gan.offset(0, dy, 0), duoi = o.below();
			// không chồng lên khối tạm: cái dưới vỡ thì cái trên treo lơ lửng
			if (w.getBlockState(o).canBeReplaced() && !w.getBlockState(duoi).getCollisionShape(w, duoi).isEmpty() && !KhoiTam.la(w, duoi)) return o;
		}
		return null;
	}

	/** Không ai đứng trong ô: khối đặc mọc đè lên người hay quái thì họ kẹt và ngạt. */
	static boolean trong(ServerLevel w, BlockPos o) {
		return w.getEntitiesOfClass(LivingEntity.class, new AABB(o)).isEmpty();
	}

	private static BlockState khoi(String id, boolean tuong, int huong) {
		BlockState s = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(id)).defaultBlockState();
		if (!tuong || !(s.getBlock() instanceof WallBlock)) return s;
		// nối sẵn thành một dải ngang để quái không lách qua khe
		return huong % 2 == 0 ? s.setValue(WallBlock.EAST, WallSide.LOW).setValue(WallBlock.WEST, WallSide.LOW)
			: s.setValue(WallBlock.NORTH, WallSide.LOW).setValue(WallBlock.SOUTH, WallSide.LOW);
	}

	/** Người đang ngồi xem hay đang gục thì không dựng, không sửa; true là đã báo cho người ấy. */
	private static boolean nghiTay(ServerPlayer p) {
		String vi = p.isSpectator() || !p.isAlive() ? "Đang ngồi xem thì không dựng hay sửa công sự được." : Guc.dangGuc(p) ? Guc.CHUA_DUNG : null;
		if (vi != null) Chu.nhanh(p, vi, ChatFormatting.YELLOW);
		return vi != null;
	}

	private static void dung(ServerPlayer p, Loai l) {
		MoRaid.Tran t = tranCua(p);
		JsonObject o = l.muc();
		if (t == null || o == null || !Bat.co("raid2")) {
			Chu.nhanh(p, "Công sự chỉ dựng được khi đang đứng trong sân raid.", ChatFormatting.YELLOW);
			return;
		}
		if (nghiTay(p)) return;
		JsonObject so = o.getAsJsonObject("so");
		Kho k = kho(t);
		BlockPos goc = p.blockPosition();
		int[] truoc = oDat(Loai.DEN, p.getYRot(), 1).getFirst();
		Cai c = new Cai(l, p.getUUID(), Vec3.atBottomCenterOf(goc.offset(truoc[0], 0, truoc[1])), so);
		String vi = vuong(k, c.gia, c.cho, (int) coche("toi_da", 12));
		List<int[]> dat = oDat(l, p.getYRot(), Json2.nguyen(so, "dai", 5));
		if (vi == null && l != Loai.GAI && dat.stream().anyMatch(d -> satMoc(t.san().cua(), goc.getX() + d[0], goc.getZ() + d[1]) || satMoc(t.san().be(), goc.getX() + d[0], goc.getZ() + d[1])))
			vi = "Sát cửa quái ra hoặc bệ đứng dậy quá, dịch ra vài bước rồi dựng.";
		if (vi == null) {
			ServerLevel w = t.w();
			List<String> ids = Json2.dsChu(o, "khoi");
			for (int[] d : dat) {
				BlockPos day = san(w, goc.offset(d[0], 0, d[1]));
				for (int i = 0; day != null && i < ids.size(); i++) {
					BlockPos cho = day.above(i);
					if (l != Loai.GAI && !trong(w, cho) || !KhoiTam.dat(w, cho, khoi(ids.get(i), l == Loai.TUONG, huong(p.getYRot())), SONG_KHOI, t.id())) break;
					c.o.add(cho);
				}
			}
			if (c.o.isEmpty()) vi = "Chỗ này không đặt được, bước sang chỗ trống rồi thử lại.";
		}
		if (vi != null) {
			Chu.nhanh(p, vi, ChatFormatting.YELLOW);
			return;
		}
		mua(k, c);
		am(t.w(), c.cho, SoundEvents.ANVIL_LAND, 0.4f, 1.6f);
		t.bao(p.getGameProfile().name() + " dựng " + Json2.chu(o, "ten", l.ma) + ". Còn " + k.diem + " điểm.");
	}

	// ---------- trang ----------
	private void veTrang(ServerPlayer p, Man man) {
		MoRaid.Tran t = tranCua(p);
		if (t == null) {
			man.them(Khoi.dong("Công sự chỉ dựng được khi đang đứng trong sân raid. Hạ quái trong trận để có điểm."));
			return;
		}
		Kho k = kho(t);
		man.them(Khoi.dong("Điểm của đội: " + k.diem + ". Đang đứng " + k.cai.size() + "/" + (int) coche("toi_da", 12) + " công sự.").mau("gold"));
		man.them(Khoi.dong("Công sự mọc trước mặt bạn 2 bước. Gõ nhanh: /congsu tuong, gai, no, co, chuong, den."));
		for (Loai l : Loai.values()) {
			JsonObject o = l.muc();
			if (o == null) continue;
			int gia = Json2.nguyen(o.getAsJsonObject("so"), "gia", 10);
			man.them(Khoi.muc(Json2.chu(o, "ten", l.ma) + " (" + gia + " điểm). " + Json2.chu(o, "mo_ta", "")).mon(Json2.chu(o, "mon", "minecraft:stone"))
				.nut(new Nut("dung:" + l.ma, "Dựng", k.diem < gia)));
		}
		for (Cai c : k.cai) {
			int gia = giaSua(c.gia, c.mau, c.toiDa);
			if (gia == 0) continue;
			JsonObject o = c.loai.muc();
			Khoi x = Khoi.thanh((o == null ? c.loai.ma : Json2.chu(o, "ten", c.loai.ma)) + (k.nghi ? ", sửa tốn " + gia + " điểm" : ", đợi nghỉ mới sửa được"), c.mau / c.toiDa);
			man.them(k.nghi ? x.nut(new Nut("sua:" + c.ma, "Sửa", k.diem < gia)) : x);
		}
	}

	private void bam(ServerPlayer p, String nut) {
		if (nut.startsWith("dung:")) {
			Loai l = Loai.cua(nut.substring(5));
			if (l != null) dung(p, l);
		} else if (nut.matches("sua:[0-9]{1,6}")) {
			MoRaid.Tran t = tranCua(p);
			if (t == null || nghiTay(p)) return;
			String vi = sua(kho(t), Integer.parseInt(nut.substring(4)));
			Chu.nhanh(p, vi == null ? "Sửa xong." : vi, vi == null ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
		}
		So2.moTrang(p, TRANG);
	}

	// ---------- mốc của trận ----------
	@Override
	public void batDau(MoRaid.Tran t) {
		if (!Bat.co("raid2")) return;
		kho(t);
		for (ServerPlayer p : t.nguoi()) Chu.chat(p, "Hạ quái được điểm công sự của cả đội. Gõ /congsu để dựng tường, bẫy, tháp nỏ, cờ, chuông, đèn.", ChatFormatting.AQUA);
	}

	@Override
	public void moDot(MoRaid.Tran t, int dot) {
		kho(t).nghi = false;
	}

	@Override
	public void quaiSinh(MoRaid.Tran t, Mob m) {
		dang = kho(t);
		dang.quai.put(m.getUUID(), m);
	}

	@Override
	public void quaiHa(MoRaid.Tran t, LivingEntity m, @Nullable ServerPlayer p) {
		Kho k = kho(t);
		if (!k.xong) k.diem += (int) coche("diem_ha", 1);
		if (m != null) k.quai.remove(m.getUUID());
	}

	@Override
	public void nghi(MoRaid.Tran t, int dotVuaXong) {
		Kho k = kho(t);
		k.nghi = true;
		if (Bat.co("raid2") && (k.diem > 0 || !k.cai.isEmpty())) t.bao("Đội có " + k.diem + " điểm: /congsu để dựng thêm hoặc sửa công sự.");
	}

	@Override
	public void het(MoRaid.Tran t, MoRaid.KetQua kq) {
		kho(t).xong = true;
	}

	@Override
	public void don(MoRaid.Tran t) {
		if (!(t.nho().remove(GOI) instanceof Kho k)) return;
		if (dang == k) dang = null;
		for (Cai c : k.cai) go(t, c);
		k.quai.keySet().forEach(SOI::remove);
	}

	@Override
	public void nhip(MoRaid.Tran t, int tuoi) {
		if (!(t.nho().get(GOI) instanceof Kho k) || k.xong || k.cai.isEmpty() || !Bat.co("raid2")) return;
		SOI.values().removeIf(s -> s.het <= Nhip2.tick());
		List<Mob> quai = quai(t);
		double gam = coche("gam", 1.5);
		int toiDaDap = (int) coche("toi_da_gam", 4);
		for (Cai c : List.copyOf(k.cai)) {
			chay(t, k, c, quai, tuoi);
			if (tuoi % 20 != 0 || !k.cai.contains(c)) continue;
			if (c.o.stream().allMatch(o -> t.w().getBlockState(o).isAir())) { // nổ phá mất khối thì không để lại công sự vô hình
				k.cai.remove(c);
				vo(t, c);
				continue;
			}
			int n = 0;
			for (Mob m : quai) {
				if (n >= toiDaDap) break;
				if (!m.isAlive() || choang(m) || !ke(c, m.position())) continue;
				m.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
				n++;
			}
			if (n == 0) continue;
			hat(t.w(), ParticleTypes.CRIT, c.cho.add(0, 1, 0), 3 * n, 0.4);
			am(t.w(), c.cho, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.25f, 1.2f);
			if (hong(k, c, gam * n)) vo(t, c);
		}
	}

	static boolean choang(Mob m) {
		MobEffectInstance cham = m.getEffect(MobEffects.SLOWNESS);
		return cham != null && cham.getAmplifier() >= CHOANG;
	}

	private static void chay(MoRaid.Tran t, Kho k, Cai c, List<Mob> quai, int tuoi) {
		ServerLevel w = t.w();
		double tam = c.so("tam", 4);
		ServerPlayer chu = null;
		for (ServerPlayer p : t.nguoi()) if (p.getUUID().equals(c.chu) && !Guc.dangGuc(p)) chu = p;
		List<Mob> gan = new ArrayList<>();
		for (Mob m : quai) if (m.isAlive() && ngang(m.position(), c.cho) <= tam && Math.abs(m.getY() - c.cho.y) <= 6) gan.add(m);
		switch (c.loai) {
			case TUONG -> { }
			case NO -> {
				if (chu == null || tuoi < c.lanSau || gan.isEmpty()) return;
				Vec3 nong = c.cho.add(0, 2.2, 0);
				ServerPlayer ten = chu;
				double danh = c.so("danh", 6) + c.so("phan", 0.5) * GayDon.goc(chu);
				for (int i : theoGan(c.cho, gan.stream().map(Mob::position).toList(), tam + 3)) {
					Mob m = gan.get(i);
					if (!mayDanh(() -> GayDon.don(ten, m, danh))) continue;
					c.lanSau = tuoi + (int) c.so("cho", 40);
					Vec3 dich = m.position().add(0, m.getBbHeight() / 2, 0);
					for (int j = 1; j <= 10; j++) hat(w, ParticleTypes.CRIT, nong.lerp(dich, j / 10.0), 1, 0);
					am(w, nong, SoundEvents.ARROW_SHOOT, 0.8f, 1);
					return;
				}
			}
			case GAI -> {
				if (tuoi < c.lanSau) return;
				// người dựng gục hay rời sân thì người khác trong đội đứng tên, gai vẫn đau
				ServerPlayer ten = chu != null ? chu : t.nguoi().stream().filter(p -> !Guc.dangGuc(p)).findFirst().orElse(null);
				int trung = 0;
				for (Mob m : gan) {
					m.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1));
					if (ten != null && mayDanh(() -> GayDon.don(ten, m, c.so("danh", 4)))) trung++; // gai chỉ mòn khi thật sự làm đau
				}
				if (trung == 0) return;
				c.lanSau = tuoi + 20;
				hat(w, ParticleTypes.CRIT, c.cho.add(0, 0.3, 0), 12, 1);
				if (hong(k, c, trung)) vo(t, c); // gai mòn dần theo số con giẫm phải
			}
			case CO -> {
				if (tuoi % 20 == 0) vong(w, ParticleTypes.HAPPY_VILLAGER, c.cho, tam);
				if (tuoi < c.lanSau) return;
				c.lanSau = tuoi + 40;
				for (ServerPlayer p : t.nguoi()) {
					float them = (float) Math.min(c.so("hoi", 1), p.getMaxHealth() - p.getHealth());
					if (them <= 0 || Guc.dangGuc(p) || ngang(p.position(), c.cho) > tam) continue;
					p.heal(them);
					if (!p.getUUID().equals(c.chu)) t.diem(c.chu).tro += them; // tự hồi cho mình không tính là công trợ
					hat(w, ParticleTypes.HEART, p.position().add(0, 2, 0), 2, 0.3);
				}
			}
			case CHUONG -> {
				if (tuoi < c.lanSau || gan.isEmpty()) return;
				c.lanSau = tuoi + (int) c.so("cho", 200);
				int choang = (int) c.so("choang", 60);
				for (Mob m : gan) {
					m.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, choang, CHOANG));
					m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, choang, 1));
					m.getNavigation().stop();
					hat(w, ParticleTypes.ENCHANTED_HIT, m.position().add(0, m.getBbHeight() + 0.2, 0), 10, 0.3);
				}
				vong(w, ParticleTypes.WAX_ON, c.cho, tam);
				am(w, c.cho, SoundEvents.BELL_BLOCK, 2, 1);
			}
			case DEN -> {
				if (tuoi % 20 == 0) vong(w, ParticleTypes.END_ROD, c.cho, tam);
				for (Mob m : gan) {
					m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false));
					SOI.put(m.getUUID(), new Soi(Nhip2.tick() + 30, 1 + c.so("them", 0.15)));
				}
			}
		}
	}

	private static void vo(MoRaid.Tran t, Cai c) {
		go(t, c);
		am(t.w(), c.cho, SoundEvents.ANVIL_LAND, 0.6f, 0.6f);
		JsonObject o = c.loai.muc();
		t.bao((o == null ? "Một công sự" : Json2.chu(o, "ten", c.loai.ma)) + " vỡ rồi!");
	}

	private static void go(MoRaid.Tran t, Cai c) {
		if (t.w() != null) for (BlockPos o : c.o) KhoiTam.go(t.w(), o);
		c.o.clear();
	}

	// ---------- hình và tiếng ----------
	static void hat(ServerLevel w, ParticleOptions p, Vec3 c, int n, double toa) {
		w.sendParticles(p, true, true, c.x, c.y, c.z, n, toa, toa / 2, toa, 0);
	}

	static void vong(ServerLevel w, ParticleOptions p, Vec3 c, double r) {
		int n = Math.clamp((int) (r * 3), 8, 32);
		for (int i = 0; i < n; i++) {
			double g = Math.PI * 2 * i / n;
			hat(w, p, c.add(Math.cos(g) * r, 0.2, Math.sin(g) * r), 1, 0);
		}
	}

	static void am(ServerLevel w, Vec3 c, SoundEvent s, float to, float cao) {
		w.playSound(null, c.x, c.y, c.z, s, SoundSource.HOSTILE, to, cao);
	}
}
