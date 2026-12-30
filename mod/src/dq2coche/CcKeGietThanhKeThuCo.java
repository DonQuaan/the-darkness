package dq2coche;

import static dq2coche.CcToQuaiLanRong.*;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.phys.AABB;

/** Kẻ giết thành kẻ thù có tên: quái thường hạ người chơi thì được đặt tên, mạnh hơn và lảng vảng quanh đó; chính người bị hạ trả thù thì có thưởng. */
public final class CcKeGietThanhKeThuCo implements CoChe {
	static final String KE_THU = "dq2.coche.kethu";
	private static final String[] BIET_DANH = {"Gai Đen", "Mắt Đỏ", "Nanh Cụt", "Vai Sẹo", "Tro Lạnh", "Móng Sắt", "Hàm Đá", "Bước Êm"};

	@Override
	public void mo(KhungCoChe k) {
		int capToi = k.nguyen("cap_toi", 3), toiDa = k.nguyen("toi_da", 3), quanh = k.nguyen("quanh", 24), tran = k.nguyen("tran_gio", 2), tro = k.nguyen("tro", 8), dong = k.nguyen("dong", 1);
		double them = k.so("mau_cap", 0.5);
		// gục rồi mới chết thì lúc chết game đã quên ai đánh: nhớ sẵn con quái lúc người chơi vừa gục
		k.moiNguoi(20, p -> {
			UUID[] guc = k.nho(p, "guc", () -> new UUID[1]);
			if (!Guc.dangGuc(p)) guc[0] = null;
			else if (guc[0] == null && p.getKillCredit() instanceof Mob x) guc[0] = x.getUUID();
		});
		k.chet(p -> {
			var nguon = p.getLastDamageSource();
			Entity ai = nguon != null && nguon.getEntity() instanceof Mob x ? x : p.getKillCredit();
			UUID guc = k.<UUID[]>nho(p, "guc", () -> new UUID[1])[0];
			if (!(ai instanceof Mob) && guc != null) ai = p.level().getEntity(guc);
			k.quen(p, "guc");
			if (!(ai instanceof Mob m) || !(m instanceof Enemy) || !m.isAlive() || !noiDat(p.level())) return;
			JsonObject ds = con(k.soTheGioi(), "kt"), r = ds.getAsJsonObject(m.getStringUUID());
			if (r == null) {
				// con được game giữ lại (đặt thẻ tên, giữ đồ, quái công trình) và quái đang trong raid gốc thì không đổi
				if (coTenRieng(m) || m.isPersistenceRequired() || m.getMaxHealth() >= 100 || CcCanBangLoaiTheoVung.cuaHeKhac(m.entityTags()) || m instanceof Raider x && x.hasActiveRaid()) return;
				if (ds.entrySet().stream().filter(x -> x.getValue().getAsJsonObject().getAsJsonObject("nan").has(p.getStringUUID())).count() >= toiDa) return;
				r = new JsonObject();
				r.add("nan", new JsonObject());
				r.addProperty("goc", m.getAttributeBaseValue(Attributes.MAX_HEALTH));
				r.addProperty("hat", p.getRandom().nextInt(BIET_DANH.length));
				r.addProperty("loai", CcCanBangLoaiTheoVung.ten(Noi.quai.ma(m).isEmpty() ? EntityType.getKey(m.getType()).toString() : Noi.quai.ma(m)));
				ds.add(m.getStringUUID(), r);
			}
			String nan = p.getName().getString();
			r.getAsJsonObject("nan").addProperty(p.getStringUUID(), nan);
			int cap = capMoi((int) Json2.so(r, "cap", 0), capToi);
			r.addProperty("cap", cap);
			String ten = danhHieu(Json2.chu(r, "loai", ""), BIET_DANH[Math.floorMod(r.get("hat").getAsInt(), BIET_DANH.length)], cap);
			r.addProperty("ten", ten);
			viTri(r, p.level(), m.blockPosition());
			m.addTag(KE_THU);
			m.setPersistenceRequired();
			m.setCanPickUpLoot(false);
			m.setHomeTo(m.blockPosition(), quanh);
			m.setCustomName(Component.literal(ten));
			m.setCustomNameVisible(true);
			m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(r.get("goc").getAsDouble() * heMau(cap, them));
			m.setHealth(m.getMaxHealth());
			k.ghi();
			Chu.chat(p, ten + " đã hạ bạn và đang lảng vảng quanh chỗ đó. Tự tay hạ nó để đòi nợ và nhận thưởng.", ChatFormatting.RED);
		});
		// đổi dạng thì sổ tìm lại theo tên (hai chỗ dưới), còn sức mạnh theo cấp phải mang sang ngay lúc này
		ServerLivingEntityEvents.MOB_CONVERSION.register((cu, moi, kieu) -> {
			if (kieu.type() == ConversionType.SINGLE && cu.entityTags().contains(KE_THU)) giuSuc(cu, moi);
		});
		k.haQuai((p, e, nguon) -> {
			if (!e.entityTags().contains(KE_THU)) return;
			JsonObject ds = con(k.soTheGioi(), "kt");
			// xuống nước hoá xác trôi thì đổi mã con vật nhưng giữ tên: tìm theo tên
			String id = ds.has(e.getStringUUID()) ? e.getStringUUID() : theoTen(ds, e.getName().getString());
			if (id == null || !(ds.remove(id) instanceof JsonObject r)) return;
			k.ghi();
			if (!r.getAsJsonObject("nan").has(p.getStringUUID())) return;
			HoSo.congSo(p, k.khoa("tra"), 1);
			int cap = r.get("cap").getAsInt();
			if (k.tranGio(p, "tra", 1, tran) == 0) { Chu.chat(p, "Đã trả xong mối thù. Giờ chơi này bạn nhận đủ " + tran + " lần thưởng báo thù rồi.", ChatFormatting.GRAY); return; }
			Chu.chat(p, "Bạn đã tự tay hạ " + Json2.chu(r, "ten", "kẻ thù") + ".", ChatFormatting.GREEN);
			k.qua(p, "nl:tro_canh", tro * cap);
			k.qua(p, "nl:dong_an", dong * cap);
		});
		k.moiNguoi(100, p -> {
			JsonObject ds = con(k.soTheGioi(), "kt");
			var w = p.level();
			for (String id : java.util.List.copyOf(ds.keySet())) {
				JsonObject r = ds.getAsJsonObject(id);
				if (!r.getAsJsonObject("nan").has(p.getStringUUID()) || !Json2.chu(r, "d", "").equals(chieu(w))) continue;
				Entity e = w.getEntity(UUID.fromString(id));
				if (e instanceof Mob m && m.isAlive()) { viTri(r, w, m.blockPosition()); if (!m.hasHome()) m.setHomeTo(m.blockPosition(), quanh); }
				else if (p.blockPosition().closerThan(cho(r), 32) && daNap(w, cho(r))) { // con đã hoá thân (giữ tên, đổi mã) thì ghi theo mã mới
					var moi = w.getEntitiesOfClass(Mob.class, new AABB(cho(r)).inflate(16), x -> x.isAlive() && x.entityTags().contains(KE_THU) && x.getName().getString().equals(Json2.chu(r, "ten", "")));
					ds.remove(id);
					if (!moi.isEmpty()) ds.add(moi.getFirst().getStringUUID(), r);
				}
				else continue;
				k.ghi();
			}
		});
		k.trang("minecraft:iron_sword", (p, man) -> {
			man.them(Khoi.dong("Mối thù bạn đã trả: " + HoSo.docSo(p, k.khoa("tra")) + ". Mỗi lần nó hạ bạn thêm thì nó mạnh thêm và thưởng cũng lớn hơn."));
			con(k.soTheGioi(), "kt").entrySet().forEach(x -> {
				JsonObject r = x.getValue().getAsJsonObject();
				if (!r.getAsJsonObject("nan").has(p.getStringUUID())) return;
				String noi = Json2.chu(r, "d", "").equals(chieu(p.level())) ? chiDuong(p, cho(r)) : "ở chiều khác";
				man.them(Khoi.the(Json2.chu(r, "ten", "") + ", " + noi).mon("minecraft:iron_sword").nut("bo:" + x.getKey(), "Thôi thù"));
			});
		}, (p, nut) -> {
			JsonObject ds = con(k.soTheGioi(), "kt");
			if (nut.startsWith("bo:") && ds.get(nut.substring(3)) instanceof JsonObject r && r.getAsJsonObject("nan").has(p.getStringUUID())) {
				r.getAsJsonObject("nan").remove(p.getStringUUID());
				if (r.getAsJsonObject("nan").size() == 0) ds.remove(nut.substring(3));
				k.ghi();
			}
			k.moTrang(p);
		});
	}

	// ---------- phần thuần ----------
	/** Mã trong sổ của kẻ thù mang đúng tên này; null khi không có. */
	static String theoTen(JsonObject ds, String ten) { return ds.entrySet().stream().filter(x -> Json2.chu(x.getValue().getAsJsonObject(), "ten", "").equals(ten)).map(java.util.Map.Entry::getKey).findFirst().orElse(null); }
	static int capMoi(int cu, int capToi) { return Math.max(1, Math.min(capToi, cu + 1)); }
	static double heMau(int cap, double them) { return 1 + them * cap; }
	static String laMa(int n) { return n >= 1 && n <= 5 ? new String[] {"I", "II", "III", "IV", "V"}[n - 1] : String.valueOf(n); }
	static String danhHieu(String loai, String bietDanh, int cap) { return loai + " " + bietDanh + " " + laMa(cap); }
}
