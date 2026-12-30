package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.Khoi;
import dqchung.Man;
import dqchung.TranCao;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/** Chúa vùng: con đầu đàn đi tuần ngoài đồng, thu quái quanh nó làm thuộc hạ và tích kho chiến lợi phẩm cho tới khi bị hạ. */
public final class CcChuaVungSongNgoaiSan implements CoChe {
	private static final String THE = "dq2.chuavung", THUOC = "dq2.thuochua";
	private KhungCoChe k;
	private int mat; // số lần liền không thấy chúa dù chỗ cuối của nó đang chạy

	@Override
	public void mo(KhungCoChe k) {
		this.k = k;
		k.dongServer(() -> mat = 0);
		k.moiNhip(600, this::sinh);
		k.moiNhip(40, this::tuan);
		// không dùng haQuai: đòn kết liễu là lửa cháy thì nguồn sát thương không có người, công vẫn phải thuộc về người vừa đánh
		ServerLivingEntityEvents.AFTER_DEATH.register((e, s) -> {
			if (e.entityTags().contains(THE) && e.getKillCredit() instanceof ServerPlayer p) k.sau(1, () -> ha(p, e));
		});
		// ngập nước lâu thì husk hoá zombie rồi drowned: game tạo con mới với mã khác, giữ thẻ và tên nhưng máu, sức đánh, cỡ về như con thường
		ServerLivingEntityEvents.MOB_CONVERSION.register((cu, moi, kieu) -> {
			if (!cu.entityTags().contains(THE) || !theoMa(k.soTheGioi(), cu.getStringUUID(), moi.getStringUUID())) return;
			mat = 0;
			trangBi(moi);
			moi.setHealth(cu.getHealth());
			k.ghi();
		});
		k.trang("minecraft:goat_horn", this::ve, (p, n) -> {});
		Nhip2.moi(200, s -> { // tắt công tắc giữa chừng thì dọn con chúa đang sống
			if (!k.bat() && k.soTheGioi().has("id") && s.overworld().getEntity(ma()) instanceof Mob m) { m.discard(); quenChua(s.overworld()); }
		});
	}

	private void sinh(MinecraftServer s) {
		ServerLevel w = s.overworld();
		JsonObject so = k.soTheGioi();
		var ds = w.players().stream().filter(p -> p.isAlive() && !p.isSpectator() && Nhip2.tuGiaoChien(p) >= 600).toList();
		if (so.has("id") || ds.isEmpty() || w.getDifficulty() == Difficulty.PEACEFUL || w.getGameTime() < Json2.so(so, "nghi", 0) || w.getRandom().nextDouble() >= k.so("ti_le", 0.2)) return;
		ServerPlayer p = ds.get(w.getRandom().nextInt(ds.size()));
		double goc = w.getRandom().nextDouble() * Math.PI * 2;
		BlockPos o = BlockPos.containing(p.getX() + Math.cos(goc) * 40, p.getY(), p.getZ() + Math.sin(goc) * 40);
		if (!w.isLoaded(o) || w.getChunkAt(o).getInhabitedTime() > k.so("o_lau", 72000)) return; // chừa chỗ người ta đang ở
		o = w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, o);
		if (boCho(w, o)) return;
		if (!w.getEntitiesOfClass(AbstractVillager.class, new AABB(o).inflate(16)).isEmpty()) return; // thây khô sẽ giết dân làng
		Mob m = EntityTypes.HUSK.create(w, EntitySpawnReason.EVENT);
		if (m == null || !w.getFluidState(o.below()).isEmpty()) return;
		String v = Vung.cua(w, o);
		m.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
		trangBi(m);
		m.setHealth(m.getMaxHealth());
		m.addTag(THE);
		m.setPersistenceRequired();
		m.setCustomName(Chu.hien("Chúa vùng " + Vung.ten(v), ChatFormatting.GOLD));
		if (!w.addFreshEntity(m)) return;
		so.addProperty("id", m.getStringUUID());
		so.addProperty("vung", v);
		so.addProperty("kho", 0);
		so.addProperty("tam", o.asLong());
		so.addProperty("cuoi", o.asLong());
		k.ghi();
		for (ServerPlayer q : w.players()) {
			double dx = o.getX() - q.getX(), dz = o.getZ() - q.getZ();
			Chu.chat(q, "Chúa vùng " + Vung.ten(v) + " vừa ra đồng, cách bạn khoảng " + (int) Math.hypot(dx, dz) + " khối về hướng " + huong(dx, dz) + chenhCao(o.getY() - q.getBlockY()) + ".", ChatFormatting.GOLD);
		}
	}

	private void trangBi(Mob m) {
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(k.so("mau", 150));
		m.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(k.so("chem", 8));
		m.getAttribute(Attributes.SCALE).setBaseValue(1.5);
		m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.7);
	}

	private void tuan(MinecraftServer s) {
		ServerLevel w = s.overworld();
		JsonObject so = k.soTheGioi();
		if (!so.has("id")) return;
		if (!(w.getEntity(ma()) instanceof Mob m) || !m.isAlive()) {
			if (w.isPositionEntityTicking(cho("cuoi")) && ++mat >= 5) quenChua(w); // thực thể nạp trễ hơn chunk nên đợi vài nhịp
			return;
		}
		mat = 0;
		so.addProperty("cuoi", m.blockPosition().asLong());
		BlockPos tam = cho("tam");
		double r = k.so("tuan", 24);
		if (m.getTarget() == null && (m.getNavigation().isDone() || !m.blockPosition().closerThan(tam, r)))
			m.getNavigation().moveTo(tam.getX() + (w.getRandom().nextDouble() - 0.5) * r, tam.getY(), tam.getZ() + (w.getRandom().nextDouble() - 0.5) * r, 1);
		var quanh = w.getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(Math.min(16, k.so("tam_thu", 10))), x -> x != m && x instanceof Enemy && x.isAlive() && x.getMaxHealth() <= 100 // chừa Wither, Warden
				&& (x.entityTags().contains(THUOC) || x.getCustomName() == null && x.entityTags().stream().noneMatch(t -> t.startsWith("dq"))));
		long thuoc = quanh.stream().filter(x -> x.entityTags().contains(THUOC)).count();
		for (Mob x : quanh) {
			if (!x.entityTags().contains(THUOC)) {
				if (thuoc++ >= k.nguyen("thuoc_ha", 4)) continue;
				x.addTag(THUOC);
				so.addProperty("kho", cuop(Json2.nguyen(so, "kho", 0), k.nguyen("moi_con", 2), k.nguyen("kho_tran", 30)));
			}
			x.addEffect(new MobEffectInstance(MobEffects.SPEED, 100, 0));
			x.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 0));
		}
		k.ghi();
	}

	private void ha(ServerPlayer p, LivingEntity e) {
		if (!k.soTheGioi().has("id") || !e.getUUID().equals(ma()) || !(e.level() instanceof ServerLevel w)) return;
		int kho = Json2.nguyen(k.soTheGioi(), "kho", 0);
		for (ServerPlayer q : w.players()) {
			if (q != p && (q.distanceToSqr(e) > 1024 || !q.isAlive() || q.isSpectator() || Guc.dangGuc(q))) continue;
			if (k.tranGio(q, "ha", 1, k.nguyen("tran_gio", 2)) <= 0) { Chu.chat(q, "Giờ này bạn đã nhận đủ chiến lợi phẩm chúa vùng.", ChatFormatting.GRAY); continue; }
			k.qua(q, "nl:tro_canh", 20 + kho * 2);
			k.qua(q, "nl:dong_an", 1 + kho / 10);
		}
		quenChua(w);
	}

	private void ve(ServerPlayer p, Man man) {
		man.them(Khoi.dong("Chúa vùng sống càng lâu càng thu nhiều thuộc hạ, kho càng đầy. Hạ nó để lấy kho."));
		if (!k.soTheGioi().has("id")) { man.them(Khoi.dong("Chưa có chúa vùng nào ở Thế giới thường.")); return; }
		double dx = cho("cuoi").getX() - p.getX(), dz = cho("cuoi").getZ() - p.getZ();
		int kho = Json2.nguyen(k.soTheGioi(), "kho", 0), tran = k.nguyen("kho_tran", 30);
		man.them(Khoi.the("Chúa vùng " + Vung.ten(Json2.chu(k.soTheGioi(), "vung", "")) + " ở hướng " + huong(dx, dz) + ", khoảng " + (int) Math.hypot(dx, dz) + " khối" + chenhCao(cho("cuoi").getY() - p.getBlockY())).mon("minecraft:goat_horn"));
		man.them(Khoi.thanh("Kho chiến lợi phẩm " + kho + "/" + tran, (double) kho / tran));
	}

	private UUID ma() { return UUID.fromString(k.soTheGioi().get("id").getAsString()); }

	private BlockPos cho(String t) { return BlockPos.of(k.soTheGioi().get(t).getAsLong()); }

	private void quenChua(ServerLevel w) {
		mat = 0;
		k.soTheGioi().remove("id");
		k.soTheGioi().addProperty("nghi", w.getGameTime() + k.nguyen("nghi_tick", 24000));
		k.ghi();
	}

	/** Con cu đổi dạng thành con moi: sổ đang ghi con cu thì chuyển sang mã mới. Trả false khi cu không phải con trong sổ. */
	static boolean theoMa(JsonObject so, String cu, String moi) {
		if (!cu.equals(Json2.chu(so, "id", ""))) return false;
		so.addProperty("id", moi);
		return true;
	}

	static int cuop(int kho, int moi, int tran) { return Math.min(tran, kho + moi); }

	/** Chỗ không được thả chúa vùng: trên công trình người chơi (o_lau chưa che được căn cứ trên trời mới dựng), hay gần đó đang đánh boss, raid. */
	static boolean boCho(ServerLevel w, BlockPos o) { return nguoiXay(o.getY()) || CcKheNutBongToi.coTran.test(w, o); }

	/** Mặt cột ở độ cao này là công trình của người chơi: đất game sinh ra dừng ở TranCao.GOC, trần xây thì tới y 1023. */
	static boolean nguoiXay(int y) { return y > TranCao.GOC + 1; }

	/** Phần chênh độ cao để nối vào câu chỉ đường; chênh ít thì rỗng. */
	static String chenhCao(int dy) { return Math.abs(dy) <= 32 ? "" : ", " + (dy < 0 ? "thấp" : "cao") + " hơn bạn khoảng " + Math.abs(dy) + " khối"; }

	/** Tám hướng; x tăng là Đông, z tăng là Nam. */
	static String huong(double dx, double dz) {
		String[] ten = {"Đông", "Đông Nam", "Nam", "Tây Nam", "Tây", "Tây Bắc", "Bắc", "Đông Bắc"};
		return ten[Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)];
	}
}
