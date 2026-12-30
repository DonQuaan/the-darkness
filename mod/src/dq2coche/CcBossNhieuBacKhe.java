package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/** Boss nhiều bậc khế: gọi lại boss đã hạ kèm điều khoản thêm chiêu; thắng thì lấy vật liệu bậc cao theo số điều khoản. */
public final class CcBossNhieuBacKhe implements CoChe {
	private static final String[] KHE = {"Xiềng tơ: rời khỏi vòng dưới chân trước khi tơ trói", "Sương rã tay: đứng gần boss kẻo yếu đi", "Gọi lính: thỉnh thoảng thêm hai lính canh"};

	private record Dau(ServerLevel w, Vec3 cho, int khe, UUID ai, UUID boss, Set<UUID> linh) {}

	private static final Map<UUID, Dau> DANG = new HashMap<>(); // mã trận -> trận đang mở
	private KhungCoChe k;

	@Override
	public void mo(KhungCoChe k) {
		this.k = k;
		k.trang("minecraft:writable_book", this::ve, (p, n) -> {
			int[] c = chon(p);
			if (n.startsWith("khe:")) c[0] ^= 1 << Math.floorMod(n.charAt(4) - '0', KHE.length);
			else if (n.equals("sau")) c[1]++;
			else if (n.startsWith("goi:")) goi(p, n.substring(4), c[0]);
			k.moTrang(p);
		});
		k.moiNhip(100, s -> s.getPlayerList().getPlayers().forEach(this::tra));
		k.dongServer(DANG::clear);
	}

	private int[] chon(ServerPlayer p) { return k.nho(p, "chon", () -> new int[2]); }

	private static boolean daHa(ServerPlayer p, String ma) { return HoSo.docSo(p, Mon2.khoa("boss2." + ma)) > 0; }

	private void ve(ServerPlayer p, Man man) {
		int[] c = chon(p);
		man.them(Khoi.dong("Ký điều khoản rồi gọi lại boss đã hạ. Mỗi điều khoản cho một mảnh thiên đăng, ký đủ ba thêm một sáp rạng đông."));
		for (int i = 0; i < KHE.length; i++) man.them(Khoi.muc(((c[0] >> i & 1) == 1 ? "[Đã ký] " : "[Chưa ký] ") + KHE[i]).nut("khe:" + i, (c[0] >> i & 1) == 1 ? "Gỡ" : "Ký"));
		List<String> ds = Kho2.tatCa("boss").keySet().stream().filter(ma -> daHa(p, ma) && !Json2.co(Kho2.mot("boss", ma), "nhap", false)).toList();
		if (ds.isEmpty()) { man.them(Khoi.dong("Bạn chưa hạ boss nào nên chưa có ai để gọi lại.")); return; }
		int dau = Math.floorMod(c[1], (ds.size() + 7) / 8) * 8;
		for (String ma : ds.subList(dau, Math.min(ds.size(), dau + 8))) man.them(Khoi.the(Json2.chu(Kho2.mot("boss", ma), "ten", ma)).mon("minecraft:writable_book").nut("goi:" + ma, "Gọi lại"));
		if (ds.size() > 8) man.nut("sau", "Xem boss khác");
	}

	private void goi(ServerPlayer p, String ma, int khe) {
		if (Kho2.mot("boss", ma) == null || !daHa(p, ma) || !p.isAlive() || p.isSpectator() || Guc.dangGuc(p)) return;
		if (DANG.values().stream().anyMatch(d -> d.ai.equals(p.getUUID()))) { Chu.chat(p, "Bạn đang có một trận theo khế chưa xong.", ChatFormatting.YELLOW); return; }
		if (khe == 0) { Chu.chat(p, "Ký ít nhất một điều khoản đã.", ChatFormatting.YELLOW); return; }
		if (!Bat.co("nd.boss")) { Chu.chat(p, "Máy chủ đang đóng phần boss, lúc khác gọi lại nhé.", ChatFormatting.YELLOW); return; }
		Vec3 cho = choGoi(p, 8);
		if (cho == null) { Chu.chat(p, "Trước mặt vướng quá, quay ra chỗ thoáng rồi gọi lại.", ChatFormatting.YELLOW); return; }
		UUID tran = UUID.randomUUID();
		double mau = 1 + k.so("mau_moi_khe", 0.1) * Integer.bitCount(khe);
		// khép trận đi thẳng qua nhịp, không xét công tắc: tắt giữa chừng vẫn phải dọn lính, tơ và sổ trận
		if (!Noi.boss.goi(ma, p.level(), cho, mau, 1, tran, (ha, duCong) -> Nhip2.sau(1, () -> xong(tran, ha, duCong)))) {
			Chu.chat(p, "Boss chưa đáp lời lúc này. Thử lại ở chỗ thoáng, xa trận khác.", ChatFormatting.YELLOW);
			return;
		}
		var than = p.level().getEntitiesOfClass(Mob.class, new AABB(cho, cho).inflate(4), m -> m.entityTags().contains("dqboss." + ma));
		DANG.put(tran, new Dau(p.level(), cho, khe, p.getUUID(), than.isEmpty() ? null : than.get(0).getUUID(), new HashSet<>()));
		dot(tran, 0);
	}

	private void dot(UUID tran, int i) {
		Nhip2.sau(k.nguyen("nhip", 160), () -> {
			Dau d = DANG.get(tran);
			if (d == null || i >= 150) return;
			k.sau(1, () -> ra(tran, d, chieuThu(d.khe, i)));
			dot(tran, i + 1);
		});
	}

	/** Một chiêu điều khoản: báo trước 30 tick bằng tiếng và hạt, rồi mới có hiệu lực. */
	private void ra(UUID tran, Dau d, int chieu) {
		var boss = d.boss == null ? null : d.w.getEntity(d.boss);
		Vec3 tam = boss == null ? d.cho : boss.position();
		Map<ServerPlayer, Vec3> dau = new HashMap<>();
		for (ServerPlayer p : d.w.players()) {
			if (!p.isAlive() || p.isSpectator() || Guc.dangGuc(p) || p.position().distanceTo(tam) >= 32) continue;
			dau.put(p, p.position());
			Chu.nhanh(p, KHE[chieu], ChatFormatting.RED);
			if (chieu == 0) vong(d.w, ParticleTypes.WITCH, p.position().add(0, 0.1, 0), 1.5);
		}
		if (chieu != 0) vong(d.w, ParticleTypes.CLOUD, tam.add(0, 0.5, 0), chieu == 1 ? 7 : 3);
		d.w.playSound(null, tam.x, tam.y, tam.z, SoundEvents.EVOKER_PREPARE_ATTACK, SoundSource.HOSTILE, 2, 1);
		k.sau(30, () -> {
			if (!DANG.containsKey(tran)) return;
			if (chieu == 2) linh(tran, d, tam);
			else dau.forEach((p, o) -> {
				if (!p.isAlive() || p.level() != d.w) return;
				if (chieu == 1 && p.position().distanceTo(tam) > 7) p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
				if (chieu != 0 || p.position().distanceTo(o) >= 1.5) return;
				p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2));
				KhoiTam.dat(d.w, p.blockPosition(), Blocks.COBWEB.defaultBlockState(), 60, tran);
			});
		});
	}

	private static void vong(ServerLevel w, ParticleOptions hat, Vec3 tam, double r) {
		for (int g = 0; g < 24; g++) w.sendParticles(hat, tam.x + r * Math.cos(g * Math.PI / 12), tam.y, tam.z + r * Math.sin(g * Math.PI / 12), 2, 0.1, 0.1, 0.1, 0);
	}

	/** Chỗ gọi boss cách người chơi xa khối theo hướng đang quay mặt, đủ thoáng (nhích lên tối đa hai khối); không có thì null. */
	static Vec3 choGoi(ServerPlayer p, double xa) {
		Vec3 c = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(xa));
		for (int cao = 0; cao <= 2; cao++)
			if (p.level().noCollision(new AABB(c.x - 1, c.y + cao, c.z - 1, c.x + 1, c.y + cao + 3, c.z + 1))) return c.add(0, cao, 0);
		return null;
	}

	private void linh(UUID tran, Dau d, Vec3 tam) {
		for (int i = 0; i < 2 && SuatQuai.con(tran) > 0 && SuatQuai.dangSong(tran) < k.nguyen("linh_toi_da", 4); i++) {
			Mob m = EntityTypes.HUSK.create(d.w, EntitySpawnReason.EVENT);
			if (m == null) return;
			m.snapTo(tam.x + (i == 0 ? 3 : -3), tam.y, tam.z, 0, 0);
			if (!d.w.noCollision(m) || !d.w.addFreshEntity(m)) continue;
			SuatQuai.nhan(tran, m);
			d.linh.add(m.getUUID());
		}
	}

	private void xong(UUID tran, boolean ha, Set<UUID> duCong) {
		Dau d = DANG.remove(tran);
		if (d == null) return;
		KhoiTam.go(tran);
		for (UUID id : d.linh) if (d.w.getEntity(id) instanceof Mob m) m.discard();
		MinecraftServer s = d.w.getServer();
		ServerPlayer goi = s.getPlayerList().getPlayer(d.ai);
		if (!ha) {
			if (goi != null) Chu.chat(goi, "Boss đã rời trận, khế huỷ. Bạn không mất gì.", ChatFormatting.GRAY);
			return;
		}
		if (goi != null && !duCong.contains(d.ai)) Chu.chat(goi, "Bạn chưa đủ công nhận vật liệu của khế: gây ít nhất 5 % máu boss hoặc ở trong sân từ nửa trận.", ChatFormatting.YELLOW);
		// ghi sổ trước rồi mới trả: người vắng nhận khi quay lại và vẫn chịu trần giờ, thoát trước đòn cuối không lách được trần
		for (UUID ai : duCong) {
			if (!(k.soTheGioi().get(ai.toString()) instanceof JsonArray)) k.soTheGioi().add(ai.toString(), new JsonArray());
			k.soTheGioi().getAsJsonArray(ai.toString()).add(Integer.bitCount(d.khe));
		}
		k.ghi();
		if (k.bat()) s.getPlayerList().getPlayers().forEach(this::tra);
	}

	/** Trả vật liệu còn nợ; mỗi mục trong sổ là số điều khoản của một trận thắng. */
	private void tra(ServerPlayer p) {
		if (!p.isAlive() || !(k.soTheGioi().get(p.getStringUUID()) instanceof JsonArray no)) return;
		k.soTheGioi().remove(p.getStringUUID());
		k.ghi();
		for (JsonElement e : no) {
			int n = e.getAsInt();
			int manh = k.tranGio(p, "manh", n, k.nguyen("tran_gio", 6));
			if (manh > 0) k.qua(p, "nl:manh_thien_dang", manh);
			boolean sap = n == KHE.length && k.tranGio(p, "sap", 1, k.nguyen("tran_sap", 2)) > 0;
			if (sap) k.qua(p, "nl:sap_rang_dong", 1);
			if (manh == 0 && !sap) Chu.chat(p, "Giờ này bạn đã nhận đủ vật liệu từ khế.", ChatFormatting.GRAY);
		}
	}

	/** Điều khoản ra chiêu ở lượt i: quay vòng qua các bit đã ký trong khe (khác 0). */
	static int chieuThu(int khe, int i) {
		int con = i % Integer.bitCount(khe);
		for (int b = 0; ; b++) if ((khe >> b & 1) == 1 && con-- == 0) return b;
	}
}
