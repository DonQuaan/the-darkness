package quantri;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import dqchung.CongTac;
import io.netty.channel.ChannelFutureListener;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementTree;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundUpdateAdvancementsPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateAdvancementsPacket.PositionedAdvancement;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Tự kiểm cây tiến độ (G11), chỉ có trên server thử. Console: "quantri-tukiem tiendo ghi" lưu tiến độ của một tài khoản thử
 * (chạy được cả với datapack cũ); "quantri-tukiem tiendo" đọc lại tệp đó, soi cấu trúc cây và gói gửi client. Log dòng [TuKiem].
 */
final class TuKiemTienDo {
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final UUID AI = UUID.fromString("00000000-0000-4000-8000-00000000d011");
	private static final Identifier GOC = Identifier.parse("dqhd:root");
	private static int dat;
	private static int hong;

	private TuKiemTienDo() {}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		if (!BAT) return;
		d.register(Commands.literal("quantri-tukiem")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS))
			.then(Commands.literal("tiendo")
				.executes(c -> {
					if (c.getSource().getEntity() != null) return 0; // chỉ console và rcon
					dat = 0;
					hong = 0;
					try {
						kiemHet(c.getSource().getServer());
					} catch (Throwable e) {
						hong++;
						Bridge.LOG.error("[TuKiem] HONG tien do: nem loi", e);
					}
					String xong = "XONG tien do: " + dat + " dat, " + hong + " HONG";
					Bridge.LOG.info("[TuKiem] {}", xong);
					c.getSource().sendSuccess(() -> Component.literal(xong), false);
					return 1;
				})
				.then(Commands.literal("ghi").executes(c -> {
					if (c.getSource().getEntity() != null) return 0;
					int n = ghi(c.getSource().getServer(), nguoi(c.getSource().getServer()));
					c.getSource().sendSuccess(() -> Component.literal("da ghi tien do: " + n + " nut xong"), false);
					return n;
				}))));
	}

	/** Người chơi thật (Fabric chặn thành tựu của FakePlayer) không đưa vào thế giới; gói gửi đi được giữ lại để soi. */
	private static final class Nghe extends ServerGamePacketListenerImpl {
		final List<ClientboundUpdateAdvancementsPacket> goi = new ArrayList<>();

		Nghe(MinecraftServer s, ServerPlayer p) {
			super(s, new Connection(PacketFlow.CLIENTBOUND), p, CommonListenerCookie.createInitial(p.getGameProfile(), false));
		}

		@Override
		public void send(Packet<?> g, ChannelFutureListener l) {
			if (g instanceof ClientboundUpdateAdvancementsPacket a) goi.add(a);
		}

		@Override
		public void send(Packet<?> g) {
			send(g, null);
		}
	}

	private static ServerPlayer nguoi(MinecraftServer s) {
		ServerPlayer p = new ServerPlayer(s, s.overworld(), new GameProfile(AI, "TienDo"), ClientInformation.createDefault());
		p.connection = new Nghe(s, p);
		return p;
	}

	private static Path tep(MinecraftServer s) {
		return s.getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR).resolve(AI + ".json");
	}

	private static void trao(PlayerAdvancements a, AdvancementHolder h) {
		List<String> con = new ArrayList<>();
		a.getOrStartProgress(h).getRemainingCriteria().forEach(con::add);
		con.forEach(c -> a.award(h, c));
	}

	private static boolean cuaMinh(Identifier id) {
		return id.getNamespace().equals("chinhmod") || id.getNamespace().equals("dqhd") && (id.getPath().equals("root") || id.getPath().startsWith("boss_") || id.getPath().startsWith("nhom_"));
	}

	/** Cho tài khoản thử xong mọi nút chinhmod, gốc và boss của cây DQ, thêm một nút cây khác. */
	private static int ghi(MinecraftServer s, ServerPlayer p) {
		PlayerAdvancements a = p.getAdvancements();
		int n = 0;
		for (AdvancementHolder h : s.getAdvancements().getAllAdvancements()) {
			if (!cuaMinh(h.id()) && !h.id().toString().equals("minecraft:husbandry/balanced_diet")) continue;
			trao(a, h);
			if (a.getOrStartProgress(h).isDone()) n++;
		}
		a.save();
		return n;
	}

	private static Set<String> daXong(Path f) throws IOException {
		Set<String> ra = new TreeSet<>();
		for (var e : JsonParser.parseString(Files.readString(f)).getAsJsonObject().entrySet())
			if (!e.getKey().contains("recipes/") && e.getValue().isJsonObject() && e.getValue().getAsJsonObject().has("done")
				&& e.getValue().getAsJsonObject().get("done").getAsBoolean()) ra.add(e.getKey());
		return ra;
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		Bridge.LOG.info("[TuKiem] {} {}: {}", ok ? "DAT " : "HONG", ten, thay);
	}

	private static long dem(Set<String> s, String dau) {
		return s.stream().filter(x -> x.startsWith(dau)).count();
	}

	private static void kiemHet(MinecraftServer s) throws Exception {
		ServerPlayer p = nguoi(s);
		Nghe nghe = (Nghe) p.connection;
		AdvancementTree cay = s.getAdvancements().tree();

		// cấu trúc
		TreeMap<String, Integer> nhom = new TreeMap<>();
		int bac = 0, bacDung = 0;
		for (AdvancementNode n : cay.nodes()) {
			Identifier id = n.holder().id();
			if (id.getNamespace().equals("chinhmod") && id.getPath().startsWith("bac")) {
				bac++;
				if (n.root().holder().id().equals(GOC)) bacDung++;
			}
			if (id.getNamespace().equals("dqhd") && id.getPath().startsWith("boss_")) nhom.merge(n.parent().holder().id().getPath(), 1, Integer::sum);
		}
		kiem("17 nut chinhmod nam trong cay DQ", bac == 17 && bacDung == 17, bacDung + "/" + bac);
		kiem("12 boss chia 4 nhom 3,2,3,4", nhom.toString().equals("{nhom_boss_1=3, nhom_boss_2=2, nhom_boss_3=3, nhom_boss_4=4}"), nhom);
		kiem("4 nhom treo thang vao goc", nhom.keySet().stream().allMatch(k -> {
			AdvancementNode n = cay.get(Identifier.fromNamespaceAndPath("dqhd", k));
			return n != null && n.parent() != null && n.parent().holder().id().equals(GOC);
		}), nhom.keySet());
		AdvancementNode anRoot = cay.get(Identifier.parse("chinhmod:root"));
		kiem("chinhmod:root con nhung an", anRoot != null && anRoot.advancement().display().isEmpty(), anRoot);

		// tiến độ cũ: đọc tệp đã lưu (từ lệnh ghi với datapack cũ nếu có), không được mất nút nào
		if (!Files.exists(tep(s))) ghi(s, p);
		Set<String> truoc = daXong(tep(s));
		PlayerAdvancements a = new PlayerAdvancements(s.getFixerUpper(), s.getPlayerList(), s.getAdvancements(), tep(s), p);
		List<String> mat = truoc.stream().filter(x -> {
			AdvancementHolder h = s.getAdvancements().get(Identifier.parse(x));
			return h == null || !a.getOrStartProgress(h).isDone();
		}).toList();
		kiem("tien do cu nap lai du", mat.isEmpty() && dem(truoc, "chinhmod:bac") == 17 && dem(truoc, "dqhd:boss_") == 12,
			truoc.size() + " nut xong (" + dem(truoc, "chinhmod:bac") + " bac, " + dem(truoc, "dqhd:boss_") + " boss), mat " + mat);
		a.save();
		Set<String> sau = daXong(tep(s));
		kiem("luu lai khong roi nut nao", sau.containsAll(truoc), truoc.size() + " -> " + sau.size());
		for (String k : nhom.keySet()) trao(a, s.getAdvancements().get(Identifier.fromNamespaceAndPath("dqhd", k))); // trong game thì tự sáng ở tick đầu

		// gói gửi client
		boolean cu = CongTac.bat("g11.loc");
		try {
			CongTac.dat("g11.loc", true);
			nghe.goi.clear();
			a.flushDirty(p, true);
			motCay(s, "loc bat", nghe.goi);

			// cây khác vẫn chạy ngầm, vẫn trao thưởng, mà không gửi gì
			AdvancementHolder khac = s.getAdvancements().get(Identifier.parse("minecraft:adventure/adventuring_time"));
			int xp = p.totalExperience;
			nghe.goi.clear();
			trao(a, khac);
			a.flushDirty(p, true);
			kiem("cay khac van xong va trao thuong", a.getOrStartProgress(khac).isDone() && p.totalExperience - xp >= 500, "xp +" + (p.totalExperience - xp));
			kiem("cay khac xong khong gui goi", nghe.goi.isEmpty(), nghe.goi.size() + " goi");

			CongTac.dat("g11.loc", false);
			nghe.goi.clear();
			a.flushDirty(p, true);
			Set<String> goc = goc(nghe.goi);
			kiem("tat cong tac thi hien lai cay khac", nghe.goi.size() == 1 && nghe.goi.getFirst().shouldReset()
				&& goc.containsAll(List.of("dqhd:root", "minecraft:adventure/root", "minecraft:husbandry/root")), goc);

			CongTac.dat("g11.loc", true);
			nghe.goi.clear();
			a.flushDirty(p, true);
			motCay(s, "bat lai", nghe.goi);
			nghe.goi.clear();
			a.flushDirty(p, true);
			kiem("khong doi gi thi khong gui lai", nghe.goi.isEmpty(), nghe.goi.size() + " goi");
		} finally {
			CongTac.dat("g11.loc", cu);
			a.clearTriggers();
		}
	}

	private static Set<String> goc(List<ClientboundUpdateAdvancementsPacket> goi) {
		Set<String> ra = new TreeSet<>();
		for (var g : goi) for (PositionedAdvancement x : g.added()) if (x.advancement().value().parent().isEmpty()) ra.add(x.advancement().id().toString());
		return ra;
	}

	/** Dựng cây y như client làm từ gói nhận được. */
	private static void motCay(MinecraftServer s, String ten, List<ClientboundUpdateAdvancementsPacket> goi) {
		if (goi.size() != 1) {
			kiem(ten + ": mot goi", false, goi.size() + " goi");
			return;
		}
		var g = goi.getFirst();
		AdvancementTree khach = new AdvancementTree();
		khach.addAll(g.added().stream().map(PositionedAdvancement::advancement).toList());
		Set<String> goc = goc(goi);
		Set<String> co = new TreeSet<>(g.added().stream().map(x -> x.advancement().id().toString()).toList());
		long tienDoLa = g.progress().keySet().stream().filter(id -> khach.get(id) == null).count();
		kiem(ten + ": client chi co mot cay", g.shouldReset() && goc.equals(Set.of("dqhd:root")) && khach.nodes().size() == co.size() && tienDoLa == 0,
			"goc " + goc + ", " + co.size() + " nut, " + g.progress().size() + " tien do, la " + tienDoLa);
		kiem(ten + ": du 17 bac, 12 boss, 4 nhom", dem(co, "chinhmod:bac") == 17 && dem(co, "dqhd:boss_") == 12 && dem(co, "dqhd:nhom_") == 4,
			dem(co, "chinhmod:bac") + "/" + dem(co, "dqhd:boss_") + "/" + dem(co, "dqhd:nhom_"));
	}
}
