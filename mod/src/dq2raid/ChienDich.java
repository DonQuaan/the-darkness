package dq2raid;

import com.google.gson.JsonObject;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dq2nen.BaiThu2;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Khoi2;
import dq2nen.Kho2;
import dq2nen.LopDon;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dq2raid.LuatCD.Canh;
import dq2raid.LuatCD.Cho;
import dq2raid.LuatCD.Kq;
import dqchung.Guc;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Tám loại chiến dịch của raid mới, cắm vào trận qua MoRaid.Nghe. Phép tính ở LuatCD; lớp này dựng cảnh từ trận thật, kéo quái, vẽ hình và báo người chơi.
 * Đợt trùm không áp luật. Hỏng một đợt thì bầy rút và quái các đợt sau mạnh lên; hỏng đủ số lần ghi trong tệp thì thua trận.
 */
public final class ChienDich implements Goi2, MoRaid.Nghe {
	private static final String GOI = "raid-chien-dich", THE = "dq2.cd.vat", KEO = "chien_dich";
	private static final double NHIP = 0.5;
	/** Vật trưng bày đang dùng, của mọi trận. Con mang thẻ mà không có ở đây là đồ sót từ lần server sập. */
	private static final Map<UUID, Entity> VAT = new HashMap<>();

	/** Trạng thái của một trận, để trong ngăn riêng Tran.nho(). */
	static final class Cuoc {
		final LuatCD luat;
		final String ten, cauLuat;
		final int hongToiDa;
		final double phat;
		final Map<UUID, Mob> quai = new HashMap<>();
		final List<String> loai = new ArrayList<>();
		final Map<String, Entity> vat = new HashMap<>();
		final Set<String> dungVat = new HashSet<>();
		final Set<UUID> dinhToi = new HashSet<>();
		/** Đợt đang chịu luật. */
		boolean dang;
		/** Luật đã phân xử, bầy đang rút. */
		boolean xong;
		int hong, demNhip;

		Cuoc(LuatCD luat, JsonObject o) {
			this.luat = luat;
			ten = Json2.chu(o, "ten", "");
			cauLuat = Json2.chu(o, "luat", Json2.chu(o, "mo_ta", ""));
			hongToiDa = (int) luat.so("hong", 3);
			phat = luat.so("phat", 1.12);
		}
	}

	@Override
	public void dangKy() {
		MoRaid.NGHE.add(this);
		LopDon.nghe((d, st) -> {
			if (!CongSu.dangMayDanh()) tiengDon(d.nguoi()); // tháp và bẫy tự đánh thì không phải người chơi gây ồn
		});
		ServerLivingEntityEvents.MOB_CONVERSION.register((cu, moi, kieu) -> {
			try {
				doiXac(cu, moi);
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] chien dich: loi khi quai doi xac", e);
			}
		});
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			if (e.entityTags().contains(THE) && !VAT.containsKey(e.getUUID())) Nhip2.sau(1, e::discard);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			List.copyOf(VAT.values()).forEach(Entity::discard);
			VAT.clear();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> VAT.clear());
		BaiThu2.dang("chien-dich", ChienDich::baiThu);
	}

	/** Trên máy thử: vật trưng bày dựng được, không bị coi là đồ sót, dời được và gỡ sạch. */
	private static void baiThu(BaiThu2.Bai b) {
		Cuoc c = new Cuoc(LuatCD.tao("cd_giu_thanh", new JsonObject(), new Random()), new JsonObject());
		List<Entity> da = new ArrayList<>();
		b.don(() -> boVat(c));
		b.goiNguoi("ThuCD");
		b.lam(() -> {
			ServerPlayer p = b.nguoi("ThuCD");
			khoi(p.level(), c, "khoi", "lodestone", 1.6, cho(p.position().add(3, 0, 0)));
			mon(p.level(), c, "mon", "torch", 1.4, cho(p.position().add(3, 2, 0)));
			da.addAll(c.vat.values());
			b.kiem("dung du khoi va mon trung bay", da.size() == 2, da);
		});
		b.nghi(5);
		b.lam(() -> {
			b.kiem("khong bi don nham", da.stream().noneMatch(Entity::isRemoved), da);
			ServerPlayer p = b.nguoi("ThuCD");
			mon(p.level(), c, "mon", "torch", 1.4, cho(p.position().add(5, 2, 0)));
			b.kiem("doi cho chu khong dung them", c.vat.size() == 2 && da.contains(c.vat.get("mon")), c.vat);
			boVat(c);
			b.kiem("go sach", da.stream().allMatch(Entity::isRemoved) && da.stream().noneMatch(e -> VAT.containsKey(e.getUUID())), VAT.size());
		});
	}

	static @Nullable Cuoc cuoc(MoRaid.Tran t) {
		return t.nho().get(GOI) instanceof Cuoc c ? c : null;
	}

	/** Chạy trên đường tính sát thương nên phải nhẹ và không được ném lỗi. */
	private static void tiengDon(ServerPlayer p) {
		try {
			MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
			if (t != null && cuoc(t) instanceof Cuoc c && c.dang && !c.xong && c.luat instanceof LuatCD.ImLang l) l.danh(p.getUUID(), Nhip2.tick(), p.isShiftKeyDown());
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] chien dich im lang loi khi tinh tieng on", e);
		}
	}

	// ---------- mốc của trận ----------
	@Override
	public void batDau(MoRaid.Tran t) {
		if (t.chienDich().isEmpty()) return;
		JsonObject o = MoRaid.muc(t.chienDich());
		LuatCD l = o == null ? null : LuatCD.tao(t.chienDich(), o.has("so") ? o.getAsJsonObject("so") : new JsonObject(), new Random());
		if (l == null) {
			Khoi2.LOG.warn("[2.0] khong co luat cho chien dich {}, tran danh thuong", t.chienDich());
			return;
		}
		Cuoc c = new Cuoc(l, o);
		t.nho().put(GOI, c);
		noi(t, "Chiến dịch: " + c.ten, ChatFormatting.GOLD);
		noi(t, c.cauLuat, ChatFormatting.YELLOW);
		noi(t, "Hỏng một đợt thì quái đợt sau mạnh hơn, hỏng " + c.hongToiDa + " đợt là thua.", ChatFormatting.GRAY);
	}

	private static void noi(MoRaid.Tran t, String chu, ChatFormatting mau) {
		for (ServerPlayer p : t.nguoi()) Chu.chat(p, chu, mau);
	}

	@Override
	public void moDot(MoRaid.Tran t, int dot) {
		Cuoc c = cuoc(t);
		if (c == null) return;
		donDot(t, c);
		if (dot >= t.soDot()) {
			t.bao("Trùm ra mặt! Luật " + c.ten + " tạm nghỉ, dồn sức hạ trùm.");
			return;
		}
		c.dang = true;
		c.luat.mo(canh(t, c), t.nguoi().size(), dot);
		noi(t, "Việc của đợt: " + c.luat.viec(), ChatFormatting.YELLOW); // câu dài, thanh đồ không đủ chỗ
	}

	@Override
	public void quaiSinh(MoRaid.Tran t, Mob m) {
		Cuoc c = cuoc(t);
		if (c == null || !c.dang) return;
		c.quai.put(m.getUUID(), m);
		if (c.xong) return; // nhịp sau dọn
		String ma = Noi.quai.ma(m);
		if (!ma.isEmpty() && !c.loai.contains(ma) && thuong(ma)) c.loai.add(ma);
		int cua = c.luat.sinh(m.getUUID());
		List<Vec3> cho = t.san().cua();
		if (cua >= 0 && cua < cho.size() && m.position().distanceToSqr(cho.get(cua)) > 64) {
			Vec3 v = cho.get(cua);
			m.teleportTo(v.x + (m.getRandom().nextDouble() - 0.5) * 3, v.y, v.z + (m.getRandom().nextDouble() - 0.5) * 3);
		}
	}

	/** Quái hoá thành con khác giữa đợt (ngâm nước, tuyết bột): khung không báo quaiSinh nữa, nên thay tên trong sổ để luật không coi là đã hạ. */
	private static void doiXac(Mob cu, Mob moi) {
		if (!(cu.level() instanceof ServerLevel w)) return;
		for (ServerPlayer p : w.players()) {
			MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
			if (t == null || !(cuoc(t) instanceof Cuoc c) || c.quai.remove(cu.getUUID()) == null) continue;
			c.quai.put(moi.getUUID(), moi);
			c.luat.doiXac(cu.getUUID(), moi.getUUID());
			return;
		}
	}

	/** Quái gọi thêm chỉ lấy loài thường, không gọi tinh anh. */
	private static boolean thuong(String ma) {
		JsonObject o = Kho2.mot("quai", ma);
		return o == null || !"tinh_anh".equals(Json2.chu(o, "loai", ""));
	}

	@Override
	public void quaiHa(MoRaid.Tran t, LivingEntity m, @Nullable ServerPlayer p) {
		Cuoc c = cuoc(t);
		if (c == null || !c.dang || c.xong || !c.quai.containsKey(m.getUUID())) return;
		Vec3 v = m.position();
		ServerLevel w = t.w();
		Double y = w == null ? null : san(w, v.x, v.y, v.z);
		Vec3 tam = t.san().tam();
		// ngã ngoài mép sân hay giữa trời thì tro rơi gần tâm, chỗ ai cũng tới được
		c.luat.ha(m.getUUID(), y != null ? new Cho(v.x, y, v.z) : cho(tam.lerp(v, 0.3)).toi(cho(tam), 0.5));
	}

	@Override
	public boolean choXong(MoRaid.Tran t, int dot) {
		Cuoc c = cuoc(t);
		if (c == null || !c.dang || c.xong) return true;
		Kq kq = c.luat.hetQuai(canh(t, c));
		if (kq == Kq.DANG) return false;
		lamHo(t, c);
		// chưa đóng đợt ở đây: phần khác của raid còn có thể thả thêm quân, đóng sớm thì đám ấy ra tới cửa là bị coi như bầy đang rút
		if (kq == Kq.HONG) {
			boVat(c);
			phanXu(t, c, kq);
		}
		return true;
	}

	@Override
	public void nghi(MoRaid.Tran t, int dotVuaXong) {
		Cuoc c = cuoc(t);
		if (c == null) return;
		if (c.dang && !c.xong && !c.luat.loi.isEmpty()) t.bao(c.luat.loi.getLast());
		donDot(t, c);
	}

	/** Trận ngã ngũ mà người còn trong sân 15 giây: luật phải thôi ngay, không trừ máu hay đếm giờ nữa. */
	@Override
	public void het(MoRaid.Tran t, MoRaid.KetQua kq) {
		Cuoc c = cuoc(t);
		if (c != null) donDot(t, c);
	}

	@Override
	public void don(MoRaid.Tran t) {
		Cuoc c = cuoc(t);
		if (c == null) return;
		donDot(t, c);
		t.nho().remove(GOI);
	}

	@Override
	public void nhip(MoRaid.Tran t, int tuoi) {
		Cuoc c = cuoc(t);
		if (c == null || !c.dang) return;
		c.quai.values().removeIf(m -> !m.isAlive());
		if (c.xong) {
			rut(t, c);
			return;
		}
		if (t.w() != null && t.nguoi().isEmpty()) return; // sân trống thì đồng hồ của đợt đứng yên, giống khung trận
		Canh k = canh(t, c);
		Kq kq = c.luat.nhip(k, NHIP);
		lamHo(t, c);
		if (kq != Kq.DANG) {
			boVat(c);
			phanXu(t, c, kq);
			return;
		}
		if (t.w() != null) {
			keo(c, k);
			ve(t.w(), t, c, k);
		}
		if (++c.demNhip > 3 && c.demNhip % 2 == 0 && c.luat.loi.isEmpty()) t.bao(c.luat.dong());
		if (!c.luat.loi.isEmpty()) {
			t.bao(c.luat.loi.getLast());
			c.luat.loi.clear();
			c.demNhip = 0; // giữ lời báo 2 giây trước khi dòng tình hình đè lên
			chuong(t, SoundEvents.NOTE_BLOCK_BELL.value(), 0.9);
		}
	}

	// ---------- việc luật nhờ ----------
	private static void phanXu(MoRaid.Tran t, Cuoc c, Kq kq) {
		c.xong = true;
		c.luat.goi.clear();
		t.boHangCho(); // việc của đợt đã phân xử thì không bắt đánh tiếp đám chưa ra
		if (kq == Kq.THANG) {
			t.bao(c.quai.isEmpty() ? "Xong đợt!" : "Xong việc của đợt, bầy còn lại bỏ chạy!");
			chuong(t, SoundEvents.PLAYER_LEVELUP, 1.2);
			return;
		}
		c.hong++;
		chuong(t, SoundEvents.BELL_BLOCK, 0.6);
		if (c.hong >= c.hongToiDa) {
			t.dung(MoRaid.KetQua.THUA, c.luat.viSao() + ", hỏng " + c.hong + " đợt của chiến dịch " + c.ten);
			return;
		}
		t.nhanHe(c.phat, c.phat);
		t.bao(c.luat.viSao() + ", hỏng đợt này (" + c.hong + "/" + c.hongToiDa + ").");
		noi(t, c.luat.viSao() + ", hỏng đợt này (" + c.hong + "/" + c.hongToiDa + "). Quái các đợt sau mạnh hơn " + (int) Math.round((c.phat - 1) * 100) + "%.", ChatFormatting.RED);
	}

	private static void lamHo(MoRaid.Tran t, Cuoc c) {
		for (int cua : List.copyOf(c.luat.goi)) if (!c.loai.isEmpty()) t.tha(c.loai.get((c.demNhip + c.quai.size()) % c.loai.size()), cua);
		c.luat.goi.clear();
		if (c.luat instanceof LuatCD.SanTuong l) {
			for (UUID u : l.moi) if (c.quai.get(u) instanceof Mob m && m.getAttribute(Attributes.MAX_HEALTH) != null) {
				m.getAttribute(Attributes.MAX_HEALTH).addOrReplacePermanentModifier(new AttributeModifier(Identifier.fromNamespaceAndPath("thapdem", "cd_tuong_an"), l.heMau() - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
				m.setHealth(m.getMaxHealth());
			}
			l.moi.clear();
			if (l.hoi > 0) for (UUID u : l.tuong) if (c.quai.get(u) instanceof Mob m && m.isAlive()) m.setHealth((float) Math.min(m.getMaxHealth(), m.getHealth() + m.getMaxHealth() * l.so("hoi", 0.06) * l.hoi));
			l.hoi = 0;
		}
		if (c.luat instanceof LuatCD.HaiCua l && l.khop) {
			l.khop = false;
			for (ServerPlayer p : t.nguoi()) if (!Guc.dangGuc(p)) p.heal((float) l.so("hoi", 6));
			l.loi.add("Hai bầy hết cùng lúc, cả đội hồi máu!");
		}
	}

	/** Bầy bỏ chạy: khói nhẹ rồi biến mất, không rơi đồ, không tính hạ. */
	private static void rut(MoRaid.Tran t, Cuoc c) {
		for (Mob m : List.copyOf(c.quai.values())) {
			if (t.w() != null) hat(t.w(), ParticleTypes.POOF, m.position().add(0, m.getBbHeight() / 2, 0), 8, 0.3, 0.02);
			m.discard();
		}
		c.quai.clear();
	}

	/** Quái không có ai trong 6 khối thì bỏ người, đi tới lõi hay tới xe. */
	private static void keo(Cuoc c, Canh k) {
		Cho d = c.luat.dich();
		if (d == null) return;
		for (Mob m : c.quai.values()) {
			Cho o = cho(m.position());
			boolean ban = m.isPassenger();
			for (LuatCD.Nguoi p : k.nguoi()) ban |= p.o().gan(o, 6);
			if (ban) KeoQuai.tha(m, KEO);
			else KeoQuai.keo(m, KEO, new Vec3(d.x(), d.y(), d.z()), o.gan(d, 2));
		}
	}

	private static Canh canh(MoRaid.Tran t, Cuoc c) {
		List<LuatCD.Nguoi> nguoi = new ArrayList<>();
		for (ServerPlayer p : t.nguoi()) if (p.isAlive() && !p.isSpectator() && !Guc.dangGuc(p)) nguoi.add(new LuatCD.Nguoi(p.getUUID(), cho(p.position()), p.isShiftKeyDown()));
		List<LuatCD.Quai> quai = new ArrayList<>();
		for (Mob m : c.quai.values()) if (m.isAlive()) quai.add(new LuatCD.Quai(m.getUUID(), cho(m.position())));
		List<Cho> cua = new ArrayList<>();
		for (Vec3 v : t.san().cua()) cua.add(cho(v));
		return new Canh(nguoi, quai, cho(t.san().tam()), cua);
	}

	private static Cho cho(Vec3 v) {
		return new Cho(v.x, v.y, v.z);
	}

	private static void donDot(MoRaid.Tran t, Cuoc c) {
		boVat(c);
		for (ServerPlayer p : t.nguoi()) if (c.dinhToi.contains(p.getUUID())) sang(p);
		c.dinhToi.clear();
		c.quai.values().forEach(m -> KeoQuai.tha(m, KEO));
		c.quai.clear();
		c.loai.clear();
		c.dang = c.xong = false;
		c.demNhip = 0;
	}

	private static void sang(ServerPlayer p) {
		p.removeEffect(MobEffects.WITHER);
		p.removeEffect(MobEffects.DARKNESS);
	}

	// ---------- hình ----------
	private static void ve(ServerLevel w, MoRaid.Tran t, Cuoc c, Canh k) {
		c.dungVat.clear();
		switch (c.luat) {
			case LuatCD.GiuThanh l -> {
				khoi(w, c, "loi", "lodestone", 1.6, l.o);
				khoi(w, c, "den", "sea_lantern", 0.9, new Cho(l.o.x(), l.o.y() + 1.6, l.o.z()));
				vong(w, l.canh > 0 ? 0xFF5252 : 0x80D8FF, l.o, l.so("tam_gam", 3.5));
			}
			case LuatCD.HoTong l -> {
				Cho x = duoiDat(w, l.xe());
				khoi(w, c, "xe", "barrel", 1.4, x);
				khoi(w, c, "den", "soul_lantern", 1, new Cho(x.x(), x.y() + 1.4, x.z()));
				vong(w, l.ket == 2 ? 0xFF5252 : l.ket == 1 ? 0xFFD54F : 0x69F0AE, x, l.so("tam_kem", 5));
				Cho d = duoiDat(w, l.den);
				for (int i = 0; i < 6; i++) hat(w, new DustParticleOptions(0x69F0AE, 1.6f), new Vec3(d.x(), d.y() + i * 0.7, d.z()), 1, 0.05, 0);
			}
			case LuatCD.SanTuong l -> {
				if (l.lo) for (UUID u : l.tuong) if (c.quai.get(u) instanceof Mob m) loDau(w, m, l.dauHieu());
			}
			case LuatCD.ThuTro l -> {
				khoi(w, c, "be", "chiseled_stone_bricks", 1.2, l.be);
				vong(w, 0xFFB74D, l.be, l.so("tam_be", 3));
				int i = 0;
				for (LuatCD.ThuTro.Dam d : l.dat) {
					mon(w, c, "tro" + i++, "blaze_powder", 0.8, new Cho(d.o.x(), d.o.y() + 0.5, d.o.z()));
					if (d.con > 8 || c.demNhip % 2 == 0) hat(w, ParticleTypes.SMALL_FLAME, new Vec3(d.o.x(), d.o.y() + 0.3, d.o.z()), 2, 0.15, 0.005);
				}
				for (LuatCD.Nguoi p : k.nguoi()) if (l.mang.containsKey(p.id())) hat(w, ParticleTypes.SMALL_FLAME, new Vec3(p.o().x(), p.o().y() + 2.2, p.o().z()), l.mang.get(p.id()), 0.2, 0.01);
			}
			case LuatCD.DemDai l -> {
				int i = 0;
				for (LuatCD.DemDai.Duoc d : l.duoc) {
					mon(w, c, "duoc" + i++, "torch", 1.4, new Cho(d.o.x(), d.o.y() + (d.ai == null ? 0.7 : 2.6), d.o.z()));
					hat(w, ParticleTypes.FLAME, new Vec3(d.o.x(), d.o.y() + (d.ai == null ? 1.2 : 3), d.o.z()), 3, 0.08, 0.01);
					vong(w, d.ai == null ? 0xFF8A65 : 0xFFE082, d.o, d.sang);
				}
				for (ServerPlayer p : t.nguoi()) {
					if (l.toi.contains(p.getUUID())) {
						// không gia hạn khi còn dài, nếu không thì hiệu ứng chẳng bao giờ tới lúc trừ máu
						if (c.dinhToi.add(p.getUUID()) || !p.hasEffect(MobEffects.WITHER)) p.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 0));
						p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
					} else if (c.dinhToi.remove(p.getUUID())) sang(p);
				}
			}
			case LuatCD.HaiCua l -> l.phia.forEach((u, phia) -> {
				if (c.quai.get(u) instanceof Mob m) hat(w, new DustParticleOptions(phia == 0 ? 0xFF5252 : 0x448AFF, 1.5f), m.position().add(0, m.getBbHeight() + 0.5, 0), 3, 0.12, 0);
			});
			case LuatCD.ImLang l -> {
				if (l.on > l.so("vach", 35)) for (LuatCD.Nguoi p : k.nguoi()) hat(w, ParticleTypes.NOTE, new Vec3(p.o().x(), p.o().y() + 2.3, p.o().z()), l.on > 75 ? 4 : 1, 0.3, 1);
			}
			case LuatCD.LienTram l -> {
				if (l.chuoi >= 3) for (LuatCD.Nguoi p : k.nguoi()) hat(w, ParticleTypes.CRIT, new Vec3(p.o().x(), p.o().y() + 1, p.o().z()), Math.min(12, l.chuoi), 0.4, 0.1);
				if (l.cat <= 10 && c.demNhip % 2 == 0) chuong(t, SoundEvents.NOTE_BLOCK_HAT.value(), 1.6);
			}
		}
		c.vat.entrySet().removeIf(x -> {
			if (c.dungVat.contains(x.getKey())) return false;
			go(x.getValue());
			return true;
		});
	}

	private static void loDau(ServerLevel w, Mob m, int dau) {
		Vec3 v = m.position();
		double cao = m.getBbHeight();
		switch (dau) {
			case 0 -> hat(w, ParticleTypes.CLOUD, v.add(0, cao + 0.4, 0), 10, 0.15, 0.02);
			case 1 -> hat(w, ParticleTypes.SOUL_FIRE_FLAME, v.add(0, 0.15, 0), 12, 0.4, 0.01);
			case 2 -> hat(w, ParticleTypes.NOTE, v.add(0, cao * 0.7, 0), 6, 0.6, 1);
			default -> hat(w, ParticleTypes.ELECTRIC_SPARK, v.add(0, cao / 2, 0), 14, 0.35, 0.05);
		}
	}

	private static void hat(ServerLevel w, ParticleOptions p, Vec3 c, int n, double toa, double v) {
		w.sendParticles(p, true, true, c.x, c.y, c.z, n, toa, toa, toa, v);
	}

	private static void vong(ServerLevel w, int rgb, Cho c, double r) {
		ParticleOptions p = new DustParticleOptions(rgb, 1.3f);
		int n = Math.clamp((int) (r * 4), 8, 32);
		for (int i = 0; i < n; i++) {
			double g = Math.PI * 2 * i / n;
			hat(w, p, new Vec3(c.x() + Math.cos(g) * r, c.y() + 0.2, c.z() + Math.sin(g) * r), 1, 0, 0);
		}
	}

	/** Tiếng báo cho riêng từng người, để cả đội đứng gần nhau không nghe chồng nhiều tiếng. */
	private static void chuong(MoRaid.Tran t, SoundEvent s, double cao) {
		for (ServerPlayer p : t.nguoi()) if (p.connection != null) p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(s), SoundSource.PLAYERS, p.getX(), p.getY(), p.getZ(), 0.7f, (float) cao, p.getRandom().nextLong()));
	}

	/** Mặt sàn dưới một điểm (lên 2, xuống 10 khối); null khi không có hay chunk chưa nạp. */
	private static @Nullable Double san(ServerLevel w, double x, double y, double z) {
		if (w.getChunkSource().getChunkNow(Mth.floor(x) >> 4, Mth.floor(z) >> 4) == null) return null;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int i = Mth.floor(y) + 2; i >= Mth.floor(y) - 10; i--) {
			var h = w.getBlockState(p.set(Mth.floor(x), i, Mth.floor(z))).getCollisionShape(w, p);
			if (h.isEmpty()) continue;
			double mat = i + h.max(Direction.Axis.Y);
			if (w.getBlockState(p.set(Mth.floor(x), i + 1, Mth.floor(z))).getCollisionShape(w, p).isEmpty()) return mat;
		}
		return null;
	}

	private static Cho duoiDat(ServerLevel w, Cho c) {
		Double y = san(w, c.x(), c.y(), c.z());
		return y == null ? c : new Cho(c.x(), y, c.z());
	}

	private static void khoi(ServerLevel w, Cuoc c, String khoa, String id, double co, Cho o) {
		dat(w, c, khoa, EntityTypes.BLOCK_DISPLAY, "block_state:{id:\"minecraft:" + id + "\"}", -co / 2, co, o);
	}

	private static void mon(ServerLevel w, Cuoc c, String khoa, String id, double co, Cho o) {
		dat(w, c, khoa, EntityTypes.ITEM_DISPLAY, "item:{id:\"minecraft:" + id + "\",count:1},billboard:\"vertical\"", 0, co, o);
	}

	/** Có rồi thì dời tới chỗ mới, chưa có thì dựng. */
	private static void dat(ServerLevel w, Cuoc c, String khoa, EntityType<?> loai, String ruot, double lech, double co, Cho o) {
		c.dungVat.add(khoa);
		Entity cu = c.vat.get(khoa);
		if (cu != null && !cu.isRemoved()) {
			if (cu.position().distanceToSqr(o.x(), o.y(), o.z()) > 1e-4) cu.teleportTo(o.x(), o.y(), o.z());
			return;
		}
		if (cu != null) go(cu);
		String s = String.format(Locale.ROOT, "{%s,transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[%.3ff,0f,%.3ff],scale:[%.3ff,%.3ff,%.3ff]},"
			+ "brightness:{sky:15,block:15},view_range:2f,teleport_duration:10,Tags:[\"%s\"]}", ruot, lech, lech, co, co, co, THE);
		try {
			Entity e = EntityType.loadEntityRecursive(loai, TagParser.parseCompoundFully(s), w, EntitySpawnReason.COMMAND, x -> x);
			if (e == null) return;
			e.snapTo(o.x(), o.y(), o.z(), 0, 0);
			VAT.put(e.getUUID(), e); // ghi sổ trước khi thêm, để ENTITY_LOAD không coi là đồ sót
			if (w.addFreshEntity(e)) c.vat.put(khoa, e);
			else VAT.remove(e.getUUID());
		} catch (CommandSyntaxException e) {
			Khoi2.LOG.error("[2.0] chien dich khong dung duoc vat {}", khoa, e);
		}
	}

	private static void go(Entity e) {
		VAT.remove(e.getUUID());
		e.discard();
	}

	private static void boVat(Cuoc c) {
		c.vat.values().forEach(ChienDich::go);
		c.vat.clear();
	}
}
