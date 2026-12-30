package dq2vukhi;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Đọc Kẻ Địch: nhìn vào quái là thấy một dòng tóm tắt trên thanh đồ; bấm chuột phải để đọc đủ hệ, nết và cách trị. */
public final class DongDocKe implements Dong {
	private static final double TAM = 16;
	private static final String THE_NET = "dq2.net.", THE_TRUM = "dqboss.";

	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		LivingEntity e = nhin(p);
		if (e == null) {
			Chu.nhanh(p, "Nhìn thẳng vào quái trong " + (int) TAM + " khối để đọc", ChatFormatting.GRAY);
			return false;
		}
		// gửi nguyên tên để máy người chơi tự dịch tên quái thường sang tiếng của họ
		p.sendSystemMessage(Chu.hien("Đọc Kẻ Địch: ", ChatFormatting.GOLD).append(e.getName())
			.append(", máu " + (int) Math.ceil(e.getHealth()) + "/" + (int) Math.ceil(e.getMaxHealth()) + ", giáp " + e.getArmorValue()));
		for (String dong : doc(e)) Chu.chat(p, dong, ChatFormatting.GRAY);
		DongLaoChem.hat(p.level(), d.he().hat(), DongLaoChem.giua(e), 8, e.getBbWidth() / 2);
		DongLaoChem.tieng(p.level(), p.position(), d, 1.4F);
		return true;
	}

	/** Đang nhìn con nào thì nói ngắn về con ấy trên thanh đồ. */
	@Override
	public void cam(Dung d) {
		ServerPlayer p = d.nguoi();
		LivingEntity e = nhin(p);
		if (e == null) return;
		List<String> ds = doc(e);
		if (!ds.isEmpty()) p.sendOverlayMessage(Chu.hien("", ChatFormatting.GRAY).append(e.getName()).append(". " + ds.get(0)));
	}

	/** Con gần nhất nằm trên tia nhìn. Quái 2.0 dựng trên thú hiền chưa chọn ai vẫn đọc được: đọc không phải đánh, không cần chờ nó lao vào. */
	private static @Nullable LivingEntity nhin(ServerPlayer p) {
		Vec3 mat = p.getEyePosition(), huong = p.getLookAngle();
		LivingEntity chon = null;
		double gan = Double.MAX_VALUE;
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TAM), x -> x.isAlive() && (GayDon.duoc(p, x) || !Noi.quai.ma(x).isEmpty()))) {
			double t = DongMocKeo.doc(mat, huong, DongLaoChem.giua(e), Math.max(e.getBbWidth(), e.getBbHeight()) / 2 + 0.4, TAM);
			if (t >= 0 && t < gan && p.hasLineOfSight(e)) {
				chon = e;
				gan = t;
			}
		}
		return chon;
	}

	/** Các dòng nói về con này: quái 2.0 và trùm dữ liệu lấy từ tệp của nó, quái thường thì theo giống loài. */
	private static List<String> doc(LivingEntity e) {
		JsonObject quai = Kho2.mot("quai", Noi.quai.ma(e));
		if (quai != null) {
			Set<String> net = new LinkedHashSet<>();
			for (JsonObject x : Json2.ds(quai, "net")) net.add(Json2.chu(x, "ma", ""));
			for (String t : e.entityTags()) if (t.startsWith(THE_NET)) net.add(t.substring(THE_NET.length()));
			return tep(Json2.chu(quai, "he", ""), net, Json2.chu(quai, "diem_yeu", ""));
		}
		for (String t : e.entityTags()) {
			JsonObject trum = t.startsWith(THE_TRUM) ? Kho2.mot("boss", t.substring(THE_TRUM.length())) : null;
			if (trum != null) return tep(Json2.chu(trum, "he", ""), Set.of(), Json2.chu(trum, "meo", ""));
		}
		return List.of(yeuGiong(e.is(EntityTypeTags.SENSITIVE_TO_SMITE), e.is(EntityTypeTags.SENSITIVE_TO_BANE_OF_ARTHROPODS), e.is(EntityTypeTags.SENSITIVE_TO_IMPALING)));
	}

	private static List<String> tep(String he, Set<String> net, String yeu) {
		List<String> ra = new ArrayList<>();
		JsonObject bang = Kho2.mot("bang", "he");
		String khac = bang == null ? null : noiHe(bang.getAsJsonObject("muc"), he);
		if (khac != null) ra.add(khac);
		for (String ma : net) {
			JsonObject n = Kho2.mot("net", ma);
			if (n != null) ra.add("Nết " + Json2.chu(n, "ten", ma) + ": " + Json2.chu(n, "mo_ta", ""));
		}
		if (!yeu.isEmpty()) ra.add("Điểm yếu: " + yeu);
		return ra;
	}

	// ---- tính toán, thử được ngoài game

	/** Câu nói về hệ của địch: hệ nào khắc nó, hệ nào đánh nó bị yếu đi. muc là bảng "muc" của dq2/bang/he.json; null khi địch không có hệ. */
	static @Nullable String noiHe(JsonObject muc, String he) {
		if (!muc.has(he)) return null;
		JsonObject dich = muc.getAsJsonObject(he);
		String ra = "Hệ " + Json2.chu(dich, "ten", he) + ".";
		for (String ma : muc.keySet()) if (Json2.chu(muc.getAsJsonObject(ma), "khac", "").equals(he)) ra += " Đánh bằng hệ " + Json2.chu(muc.getAsJsonObject(ma), "ten", ma) + " thì đau hơn.";
		JsonObject kem = muc.getAsJsonObject(Json2.chu(dich, "khac", ""));
		if (kem != null) ra += " Đánh bằng hệ " + Json2.chu(kem, "ten", "") + " thì yếu đi.";
		return ra;
	}

	/** Điểm yếu của quái thường theo giống: xác sống, chân đốt, thuỷ sinh. */
	static String yeuGiong(boolean xacSong, boolean chanDot, boolean thuySinh) {
		if (xacSong) return "Điểm yếu: xác sống, phù phép Trừng Phạt đánh rất đau.";
		if (chanDot) return "Điểm yếu: loài chân đốt, phù phép Khắc Chế Chân Đốt đánh rất đau.";
		if (thuySinh) return "Điểm yếu: loài dưới nước, đinh ba có phù phép Đâm Xuyên đánh rất đau.";
		return "Không có điểm yếu theo loài: canh đòn rồi đánh.";
	}
}
