package quantri;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.tree.CommandNode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.ParseContext;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.gamerules.GameRules;

/** Kiểm tra, gợi ý và chạy lệnh bằng chính cây lệnh đang chạy (gồm cả lệnh của mod và datapack). */
final class CommandDesk {
	private static final int MAX_SUGGESTIONS = 60;
	private final MinecraftServer server;

	CommandDesk(MinecraftServer server) {
		this.server = server;
	}

	// ---------- Kiểm tra + gợi ý (không chạy lệnh) ----------
	JsonObject check(String cmd, int cursor) {
		JsonObject out = new JsonObject();
		CommandSourceStack src = server.createCommandSourceStack();
		var parsed = server.getCommands().suggestionBox().parse(cmd, new PanelContext(src));
		int at = cursor < 0 || cursor > cmd.length() ? cmd.length() : cursor;

		CommandSyntaxException error = null;
		try {
			server.getCommands().parseBox().parse(cmd, ParseContext.of(src)).unpack();
		} catch (CommandSyntaxException e) {
			error = e;
		}

		CommandContextBuilder<SuggestionContext> last = parsed.parseResults().getContext();
		while (last.getChild() != null) last = last.getChild();
		int done = last.getNodes().isEmpty() ? last.getRange().getStart() : last.getNodes().getLast().getRange().getEnd();

		List<Suggestion> list = suggest(cmd, src, at);
		if (cmd.isBlank()) {
			out.addProperty("state", "empty");
		} else if (error == null) {
			out.addProperty("state", "ok");
		} else {
			int from = Math.min(done, cmd.length());
			while (from < cmd.length() && cmd.charAt(from) == ' ') from++;
			final int start = from;
			List<Suggestion> tail = at == cmd.length() ? list : suggest(cmd, src, cmd.length());
			// Chưa gõ xong (còn thiếu phần sau, hoặc từ cuối còn khớp gợi ý) thì chưa gọi là sai
			boolean typing = start >= cmd.length() || tail.stream().anyMatch(s -> s.getRange().getEnd() == cmd.length() && s.getRange().getStart() >= start);
			out.addProperty("state", typing ? "incomplete" : "error");
			out.addProperty("message", error.getRawMessage().getString());
			if (!typing) {
				int near = Math.max(start, Math.min(error.getCursor() - 1, cmd.length() - 1));
				int end = cmd.indexOf(' ', near);
				if (end < 0) end = cmd.length();
				out.addProperty("start", start);
				out.addProperty("end", end);
				String fix = closest(cmd.substring(start, end), suggest(cmd.substring(0, start), src, start));
				if (fix != null) {
					out.addProperty("fix", cmd.substring(0, start) + fix + cmd.substring(end));
					out.addProperty("fixWord", fix);
				}
			}
		}

		JsonArray arr = new JsonArray();
		for (Suggestion s : list.subList(0, Math.min(list.size(), MAX_SUGGESTIONS))) {
			JsonObject o = new JsonObject();
			o.addProperty("text", s.getText());
			o.addProperty("start", s.getRange().getStart());
			o.addProperty("end", s.getRange().getEnd());
			if (s.getTooltip() != null) o.addProperty("tip", s.getTooltip().getString());
			arr.add(o);
		}
		out.add("suggestions", arr);
		out.addProperty("total", list.size());

		JsonArray usage = new JsonArray();
		CommandNode<SuggestionContext> node = last.getNodes().isEmpty() ? last.getRootNode() : last.getNodes().getLast().getNode();
		if (!last.getNodes().isEmpty()) {
			String prefix = cmd.substring(0, Math.min(done, cmd.length()));
			server.getCommands().suggestionBox().getSmartUsage(node, new PanelContext(src)).values().stream().limit(12)
				.forEach(u -> usage.add(prefix + " " + u));
		}
		out.add("usage", usage);
		return out;
	}

	private List<Suggestion> suggest(String cmd, CommandSourceStack src, int at) {
		try {
			Suggestions s = server.getCommands().suggestionBox().parse(cmd, new PanelContext(src)).computeSuggestions(at).get(2, TimeUnit.SECONDS);
			String typed = normal(cmd.substring(s.getRange().getStart(), at));
			// khớp từ đầu lên trước, của Minecraft trước của mod, ngắn trước dài
			return s.getList().stream().sorted(Comparator
				.comparing((Suggestion x) -> !normal(x.getText()).startsWith(typed))
				.thenComparing(x -> typed.isEmpty() ? 0 : x.getText().indexOf(':') > 0 && !x.getText().startsWith("minecraft:") ? 1 : 0)
				.thenComparing(x -> typed.isEmpty() ? 0 : x.getText().length())).toList();
		} catch (Exception e) {
			return List.of();
		}
	}

	/** Từ gần đúng nhất: bỏ qua hoa/thường, gạch dưới và tiền tố minecraft: (bắt được tên kiểu cũ như keepInventory). */
	private static String closest(String word, List<Suggestion> options) {
		String w = normal(word);
		if (w.isEmpty()) return null;
		String best = null;
		int limit = Math.max(1, w.length() / 3) + 1;
		int bestScore = Integer.MAX_VALUE;
		for (Suggestion s : options) {
			String o = normal(s.getText());
			int d = distance(w, o, limit);
			if (d >= limit) continue;
			// bằng nhau thì ưu tiên từ cùng chữ đầu, rồi từ dài hơn (người gõ hay thiếu chữ)
			int score = d * 4 - (!o.isEmpty() && o.charAt(0) == w.charAt(0) ? 2 : 0) - (o.length() >= w.length() ? 1 : 0);
			if (score < bestScore) {
				bestScore = score;
				best = s.getText();
			}
		}
		return best;
	}

	private static String normal(String s) {
		s = s.toLowerCase(Locale.ROOT);
		if (s.startsWith("minecraft:")) s = s.substring(10);
		return s.replace("_", "");
	}

	private static int distance(String a, String b, int limit) {
		if (Math.abs(a.length() - b.length()) >= limit) return limit;
		int[] prev = new int[b.length() + 1];
		for (int j = 0; j <= b.length(); j++) prev[j] = j;
		for (int i = 1; i <= a.length(); i++) {
			int[] cur = new int[b.length() + 1];
			cur[0] = i;
			for (int j = 1; j <= b.length(); j++) {
				int swap = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
				cur[j] = Math.min(Math.min(cur[j - 1], prev[j]) + 1, prev[j - 1] + swap);
			}
			prev = cur;
		}
		return prev[b.length()];
	}

	// ---------- Chạy lệnh ----------
	/** silent: không ghi nhật ký, không báo quản trị viên khác, không báo người bị tác động. */
	JsonObject run(String cmd, boolean silent) {
		List<String> lines = new ArrayList<>();
		boolean[] result = {false, false}; // {đã có kết quả, thành công}
		CommandSource sink = new CommandSource() {
			@Override public void sendSystemMessage(Component c) { lines.add(c.getString()); }
			@Override public boolean acceptsSuccess() { return true; }
			@Override public boolean acceptsFailure() { return true; }
			@Override public boolean shouldInformAdmins() { return !silent; }
		};
		CommandSourceStack src = server.createCommandSourceStack().withSource(sink).withCallback((ok, value) -> {
			result[1] = result[0] ? result[1] || ok : ok;
			result[0] = true;
		});
		if (!silent) Bridge.LOG.info("[Lenh] /{}", cmd);

		GameRules rules = server.getGameRules();
		boolean mute = silent && !cmd.contains("send_command_feedback") && rules.get(GameRules.SEND_COMMAND_FEEDBACK);
		if (mute) rules.set(GameRules.SEND_COMMAND_FEEDBACK, false, server);
		CleanChat.explicit = cmd.matches("(minecraft:)?tellraw\\s.*");
		try {
			server.getCommands().performPrefixedCommand(src, cmd);
		} finally {
			CleanChat.explicit = false;
			if (mute) rules.set(GameRules.SEND_COMMAND_FEEDBACK, true, server);
		}
		JsonObject o = new JsonObject();
		o.addProperty("ok", result[0] && result[1]);
		o.addProperty("output", String.join("\n", lines));
		return o;
	}
}
