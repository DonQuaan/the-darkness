package dq2quai;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;

/**
 * Đột biến theo môi trường: quái 2.0 thù địch sinh trong mưa, dông, tuyết hay gần dung nham có ít phần trăm mang thêm một nết hợp cảnh,
 * tên có tiền tố, hạ được thì thêm nguyên liệu. Mỗi con chỉ quay một lần (thẻ lưu cùng con); nết và tên do khung quái và game giữ lại.
 */
final class DotBien implements Goi2 {
	/** Con đã quay; con trúng thì mang thêm thẻ "dq2.db.&lt;cảnh&gt;". */
	static final String DA_QUAY = "dq2.db";
	private static final String THE = "dq2.db.";
	/** Dung nham trong chừng này khối ngang (dọc một nửa) thì tính là gần. */
	private static final int GAN_NGANG = 4;

	/** Cảnh xếp theo thứ tự ưu tiên; net: nết hợp cảnh, con đã có nết đầu thì lấy nết sau. */
	enum Canh {
		DUNG_NHAM("Ám Lửa", "no_khi_chet", "de_vung"),
		DONG("Nhiễm Sấm", "day_lui", "lao_toi"),
		TUYET("Phủ Tuyết", "giap_truoc", "keo_gan"),
		MUA("Đẫm Mưa", "manh_mua", "hut_mau");

		final String tienTo;
		final List<String> net;

		Canh(String tienTo, String... net) {
			this.tienTo = tienTo;
			this.net = List.of(net);
		}

		String the() {
			return THE + name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	@Override
	public void dangKy() {
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			try {
				// hỏi thẻ trước: phần lớn thực thể không phải quái 2.0
				if (e instanceof Mob m && !Noi.quai.ma(m).isEmpty() && !m.entityTags().contains(DA_QUAY) && Bat.co("nd.quai")) Nhip2.sau(1, () -> quay(m));
			} catch (RuntimeException x) {
				Khoi2.LOG.error("[2.0] loi khi xet dot bien", x);
			}
		});
		ServerLivingEntityEvents.MOB_CONVERSION.register((cu, moi, kieu) -> goTen(moi));
		Nhip2.HA_QUAI.add(DotBien::haQuai);
	}

	// ---------- phần tính ----------
	static @Nullable Canh canh(boolean dungNham, boolean dong, boolean tuyet, boolean mua) {
		if (dungNham) return Canh.DUNG_NHAM;
		if (dong) return Canh.DONG;
		if (tuyet) return Canh.TUYET;
		return mua ? Canh.MUA : null;
	}

	/** Cảnh ghi trên thẻ của con quái; null khi nó không đột biến. */
	static @Nullable Canh canhCua(Set<String> the) {
		for (Canh c : Canh.values()) if (the.contains(c.the())) return c;
		return null;
	}

	/** Con trong trận và con do lồng hay phân thân sinh ra thì không đột biến. */
	static boolean duocQuay(Set<String> the) {
		return !the.contains("quantri.spawner") && !the.contains(SoQuai.THE_TRAN);
	}

	static boolean dich(JsonObject loai) {
		String l = Json2.chu(loai, "loai", "");
		return l.equals("thu_dich") || l.equals("tinh_anh");
	}

	static double tiLe() {
		return Json2.so(SoSan.so("dot_bien_theo_moi_truong"), "ti_le", 0.06);
	}

	// ---------- trong game ----------
	private static void quay(Mob m) {
		if (m.isRemoved() || !m.isAlive() || !(m.level() instanceof ServerLevel w) || !Bat.co("nd.quai")) return;
		if (m.entityTags().contains(DA_QUAY) || !duocQuay(m.entityTags())) return;
		m.addTag(DA_QUAY);
		JsonObject loai = Kho2.mot("quai", Noi.quai.ma(m));
		if (loai == null || !dich(loai) || m.getRandom().nextDouble() >= tiLe()) return;
		Canh c = canhTai(w, m.blockPosition());
		if (c == null) return;
		for (String net : c.net) {
			if (SoQuai.coNet(m, net) || !SoQuai.themNet(m, net)) continue;
			m.addTag(c.the());
			Component cu = m.getCustomName();
			if (cu != null) m.setCustomName(Component.literal(c.tienTo + " " + cu.getString()).withStyle(cu.getStyle()));
			return;
		}
	}

	private static @Nullable Canh canhTai(ServerLevel w, BlockPos o) {
		// NONE khi không mưa, chỗ khuất trời hay vùng không có mưa
		Biome.Precipitation roi = w.precipitationAt(o);
		boolean uot = roi != Biome.Precipitation.NONE;
		return canh(ganDungNham(w, o), uot && w.isThundering(), roi == Biome.Precipitation.SNOW, roi == Biome.Precipitation.RAIN);
	}

	private static boolean ganDungNham(ServerLevel w, BlockPos o) {
		for (BlockPos x : BlockPos.betweenClosed(o.offset(-GAN_NGANG, -GAN_NGANG / 2, -GAN_NGANG), o.offset(GAN_NGANG, GAN_NGANG / 2, GAN_NGANG)))
			if (w.isLoaded(x) && w.getBlockState(x).is(Blocks.LAVA)) return true;
		return false;
	}

	/** Con hoá thành con khác mất loài và nết, nên bỏ luôn tên và thẻ đột biến. */
	private static void goTen(Mob moi) {
		Canh c = canhCua(moi.entityTags());
		if (c == null) return;
		Component ten = moi.getCustomName();
		if (ten != null && ten.getString().startsWith(c.tienTo + " ")) moi.setCustomName(null);
		moi.removeTag(c.the());
	}

	private static void haQuai(ServerPlayer p, LivingEntity e, DamageSource nguon) {
		// mã rỗng: con đã được thuần, khung quái gỡ thẻ loài nhưng thẻ cảnh còn đó
		if (Noi.quai.ma(e).isEmpty() || canhCua(e.entityTags()) == null || !duocQuay(e.entityTags()) || !Bat.co("nd.quai")) return;
		long duoc = NguyenLieu.roi(p, "dong_an", Json2.so(SoSan.so("dot_bien_theo_moi_truong"), "thuong", 1));
		if (duoc > 0) Chu.nhanh(p, "Quái đột biến để lại " + duoc + " " + NguyenLieu.ten("dong_an") + ".", ChatFormatting.AQUA);
	}
}
