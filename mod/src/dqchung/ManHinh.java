package dqchung;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;

/**
 * Màn hình chung. Server gửi dq:man; client gửi dq:bam khi bấm nút và dq:mo khi bấm G. Người không có kênh dq:man thì thấy
 * cùng nội dung trong chat, nút là chữ bấm được (chạy "/dq bam").
 */
public final class ManHinh {
	/** Màn mở khi client bấm G. */
	static final String MAC_DINH = "viec";
	static final int MOI_GIAY = 5;
	static final int DAI_NHAN = 255;
	private static final int DAI_GUI = 30_000;

	record GoiMan(String json) implements CustomPacketPayload {
		static final Type<GoiMan> TYPE = new Type<>(Identifier.fromNamespaceAndPath("dq", "man"));
		static final StreamCodec<io.netty.buffer.ByteBuf, GoiMan> CODEC = ByteBufCodecs.STRING_UTF8.map(GoiMan::new, GoiMan::json);

		@Override
		public Type<GoiMan> type() {
			return TYPE;
		}
	}

	record GoiBam(String json) implements CustomPacketPayload {
		static final Type<GoiBam> TYPE = new Type<>(Identifier.fromNamespaceAndPath("dq", "bam"));
		static final StreamCodec<io.netty.buffer.ByteBuf, GoiBam> CODEC = ByteBufCodecs.stringUtf8(DAI_NHAN).map(GoiBam::new, GoiBam::json);

		@Override
		public Type<GoiBam> type() {
			return TYPE;
		}
	}

	record GoiMo(String json) implements CustomPacketPayload {
		static final Type<GoiMo> TYPE = new Type<>(Identifier.fromNamespaceAndPath("dq", "mo"));
		static final StreamCodec<io.netty.buffer.ByteBuf, GoiMo> CODEC = ByteBufCodecs.stringUtf8(DAI_NHAN).map(GoiMo::new, GoiMo::json);

		@Override
		public Type<GoiMo> type() {
			return TYPE;
		}
	}

	private record DangKy(BiConsumer<ServerPlayer, String> khiBam, Function<ServerPlayer, Man> dung) {}

	private static final Map<String, DangKy> DK = new ConcurrentHashMap<>();
	/** Nút đang bấm được ở màn gửi gần nhất, theo người rồi theo mã màn: id lạ hoặc nút mờ thì bỏ. */
	private static final Map<UUID, Map<String, Set<String>>> DA_GUI = new ConcurrentHashMap<>();
	/** {đầu giây, số gói trong giây đó}. */
	private static final Map<UUID, long[]> NHIP = new ConcurrentHashMap<>();

	/** Kênh gói đã đăng ký (khoiDong, chỉ server riêng); chơi đơn thì in ra chat. */
	private static boolean coGoi;

	private ManHinh() {}

	/** Đăng ký một màn: khiBam(người, id nút) xử lý nút (muốn vẽ lại thì gọi mo), dung dựng lại nội dung cho người đó. */
	public static void dangKy(String ma, BiConsumer<ServerPlayer, String> khiBam, Function<ServerPlayer, Man> dung) {
		if (DK.putIfAbsent(ma, new DangKy(khiBam, dung)) != null) throw new IllegalStateException("man dang ky hai lan: " + ma);
	}

	/** Dựng lại màn đã đăng ký rồi gửi; false nếu chưa ai đăng ký mã này. */
	public static boolean mo(ServerPlayer p, String ma) {
		DangKy d = DK.get(ma);
		if (d == null) return false;
		gui(p, d.dung().apply(p));
		return true;
	}

	/** Gửi một màn đã dựng: qua dq:man, không có kênh thì in ra chat. */
	public static void gui(ServerPlayer p, Man man) {
		Set<String> ids = new HashSet<>();
		man.khoi.forEach(k -> them(ids, k.nut));
		them(ids, man.nut);
		DA_GUI.computeIfAbsent(p.getUUID(), k -> new ConcurrentHashMap<>()).put(man.ma, ids);
		String json = man.json();
		if (json.getBytes(StandardCharsets.UTF_8).length >= DAI_GUI) DqChung.LOG.warn("[ManHinh] man {} qua dai, in ra chat", man.ma);
		else if (coGoi && ServerPlayNetworking.canSend(p, GoiMan.TYPE)) {
			ServerPlayNetworking.send(p, new GoiMan(json));
			return;
		}
		chu(man).forEach(p::sendSystemMessage);
	}

	/** Một lần bấm nút (gói dq:bam hoặc lệnh "/dq bam"); false nếu nút không có ở màn gửi gần nhất. */
	static boolean bam(ServerPlayer p, String ma, String nut) {
		DangKy d = DK.get(ma);
		Set<String> ids = DA_GUI.getOrDefault(p.getUUID(), Map.of()).get(ma);
		if (d == null || ids == null || !ids.contains(nut)) return false;
		d.khiBam().accept(p, nut);
		return true;
	}

	private static void them(Set<String> ids, List<Nut> ds) {
		for (Nut n : ds) if (!n.tat()) ids.add(n.id());
	}

	/** Bản chữ của màn hình; mỗi dòng mang dấu qt:hien để được hiện trong khung chat. */
	static List<Component> chu(Man man) {
		List<Component> ra = new ArrayList<>();
		ra.add(DqChung.hien("== " + man.tieuDe + " ==", ChatFormatting.GOLD));
		for (Khoi k : man.khoi) {
			String t = switch (k.loai) {
				case "thanh" -> k.chu + " [" + "■".repeat((int) Math.round(k.tyLe * 10)) + "□".repeat(10 - (int) Math.round(k.tyLe * 10)) + "] " + Math.round(k.tyLe * 100) + "%";
				case "the" -> "◆ " + k.chu;
				case "muc" -> "• " + k.chu;
				default -> k.chu;
			};
			ChatFormatting mau = mau(k.mau);
			MutableComponent d = dong().append(Component.literal(t).withStyle(mau));
			for (Nut n : k.nut) d.append(" ").append(nutChu(man.ma, n));
			ra.add(d);
		}
		if (!man.nut.isEmpty()) {
			MutableComponent d = dong();
			for (Nut n : man.nut) d.append(nutChu(man.ma, n)).append(" ");
			ra.add(d);
		}
		return ra;
	}

	private static MutableComponent dong() {
		return Component.empty().withStyle(x -> x.withInsertion(DqChung.HIEN));
	}

	private static Component nutChu(String ma, Nut n) {
		MutableComponent c = Component.literal("[" + n.chu() + "]");
		return n.tat() ? c.withStyle(ChatFormatting.DARK_GRAY)
			: c.withStyle(x -> x.withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent.RunCommand("/dq bam " + ma + " " + n.id())));
	}

	private static ChatFormatting mau(String ten) {
		if (ten == null) return ChatFormatting.WHITE;
		try {
			return ChatFormatting.valueOf(ten.toUpperCase(java.util.Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return ChatFormatting.WHITE;
		}
	}

	/** Tối đa 5 gói mỗi giây mỗi người. */
	static boolean choQua(UUID id, long bayGio) {
		long[] n = NHIP.computeIfAbsent(id, k -> new long[] {bayGio, 0});
		if (bayGio - n[0] >= 1000) {
			n[0] = bayGio;
			n[1] = 0;
		}
		return ++n[1] <= MOI_GIAY;
	}

	/** Gói từ client, không tin: sai nhịp, sai dạng hay id lạ thì bỏ. */
	static void nhanBam(ServerPlayer p, String json) {
		if (json.length() > DAI_NHAN || !choQua(p.getUUID(), Util.getMillis())) return;
		String ma;
		String nut;
		try {
			JsonObject o = JsonParser.parseString(json).getAsJsonObject();
			if (o.get("v").getAsInt() != 1) return;
			ma = o.get("ma").getAsString();
			nut = o.get("nut").getAsString();
		} catch (RuntimeException e) {
			return;
		}
		chan(p, () -> {
			if (Guc.dangGuc(p)) p.sendSystemMessage(DqChung.hien(Guc.CHUA_DUNG, ChatFormatting.RED)); // gói này không qua LenhChoi.chay nên phải tự hỏi, như nút trong chat
			else bam(p, ma, nut);
		});
	}

	static void nhanMo(ServerPlayer p) {
		if (choQua(p.getUUID(), Util.getMillis())) chan(p, () -> mo(p, MAC_DINH));
	}

	/** Lỗi trong hàm của mod khác không được đá người chơi ra. */
	private static void chan(ServerPlayer p, Runnable r) {
		try {
			r.run();
		} catch (RuntimeException e) {
			DqChung.LOG.error("[ManHinh] loi khi xu ly goi cua {}", p.getGameProfile().name(), e);
		}
	}

	static void quen(UUID id) {
		DA_GUI.remove(id);
		NHIP.remove(id);
	}

	static void khoiDong() {
		PayloadTypeRegistry.clientboundPlay().register(GoiMan.TYPE, GoiMan.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GoiBam.TYPE, GoiBam.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GoiMo.TYPE, GoiMo.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(GoiBam.TYPE, (g, c) -> nhanBam(c.player(), g.json()));
		ServerPlayNetworking.registerGlobalReceiver(GoiMo.TYPE, (g, c) -> nhanMo(c.player()));
		coGoi = true;
		lenhBam();
	}

	/** Lệnh "/dq bam" của nút trong chat. */
	static void lenhBam() {
		LenhChoi.dang("dq bam", (p, a) -> {
			if (a.length == 2 && choQua(p.getUUID(), Util.getMillis()) && !bam(p, a[0], a[1])) {
				p.sendSystemMessage(DqChung.hien("Nút này cũ rồi, mở lại màn hình nhé.", ChatFormatting.GRAY));
			}
		});
	}
}
