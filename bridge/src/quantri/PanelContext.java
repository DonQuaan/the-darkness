package quantri;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Ngữ cảnh gợi ý như của người chơi trong game, nhưng đứng ở vai console. */
final class PanelContext implements SuggestionContext {
	private final CommandSourceStack src;
	private final MinecraftServer server;
	private final HolderLookup.Provider lookups;

	PanelContext(CommandSourceStack src) {
		this.src = src;
		this.server = src.getServer();
		this.lookups = server.reloadableRegistries().lookup().filterFeatures(src.enabledFeatures());
	}

	@Override public PermissionSet permissions() { return src.permissions(); }
	@Override public FeatureFlagSet enabledFeatures() { return src.enabledFeatures(); }
	@Override public Collection<String> onlinePlayerNames() { return List.of(server.getPlayerNames()); }
	@Override public Collection<String> allTeams() { return server.getScoreboard().getTeamNames(); }
	@Override public Stream<Identifier> availableSounds() { return BuiltInRegistries.SOUND_EVENT.keySet().stream(); }
	@Override public Stream<Identifier> availablePostEffects() { return Stream.empty(); }
	@Override public MinecraftServer server() { return server; }
	@Override public Level level() { return src.getLevel(); }
	@Override public Set<ResourceKey<Level>> levels() { return server.levelKeys(); }
	@Override public Entity entity() { return null; }
	@Override public Vec3 position() { return src.getPosition(); }
	@Override public HolderLookup.Provider holderLookups() { return lookups; }

	@Override
	public CompletableFuture<Suggestions> suggestObjectiveNames(CommandContext<?> c, SuggestionsBuilder b) {
		return SuggestionContext.suggest(server.getScoreboard().getObjectiveNames(), b);
	}

	@Override
	public CompletableFuture<Suggestions> customSuggestion(CommandContext<?> c) {
		return Suggestions.empty();
	}

	@Override
	public <E> CompletableFuture<Suggestions> suggestRegistryElements(CommandContext<?> c, ResourceKey<? extends Registry<? extends E>> key,
			ElementSuggestionType type, SuggestionsBuilder b, Predicate<E> filter) {
		return lookups.<E>lookup(key).map(l -> {
			suggestRegistryElements(l, type, b, filter);
			return b.buildFuture();
		}).orElseGet(Suggestions::empty);
	}
}
