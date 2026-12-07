package dev.visitorping;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

final class SkyBlockItemIcons {
    private static final String NAMESPACE = "hypixel_skyblock";
    private static final Pattern NAME_SEPARATOR = Pattern.compile("[^a-z0-9]+");

    private SkyBlockItemIcons() {}

    static ItemStack resolve(ResourceManager resources, ItemStack source, String displayName) {
        Identifier model = source.get(DataComponents.ITEM_MODEL);
        if (displayName == null || (!source.isEmpty() && (source.has(DataComponents.CUSTOM_MODEL_DATA)
            || (source.is(Items.PLAYER_HEAD) && source.has(DataComponents.PROFILE))
            || (model != null && !model.getNamespace().equals("minecraft"))))) {
            return source;
        }
        Identifier match = findModel(resources, displayName);
        if (match != null) {
            ItemStack icon = source.isEmpty() ? new ItemStack(Items.PAPER) : source.copy();
            icon.set(DataComponents.ITEM_MODEL, match);
            return icon;
        }
        if (source.isEmpty() || source.is(Items.PLAYER_HEAD)) {
            String hash = HeadSkinIndex.find(displayName);
            if (hash != null) {
                return createHead(hash);
            }
        }
        return source;
    }

    private static ItemStack createHead(String hash) {
        String url = "https://textures.minecraft.net/texture/" + hash;
        String payload = "{\"textures\":{\"SKIN\":{\"url\":\"" + url + "\"}}}";
        String encoded = Base64.getEncoder().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        var properties = new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", encoded)));
        UUID id = UUID.nameUUIDFromBytes(("visitorping:" + hash).getBytes(StandardCharsets.UTF_8));
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        head.set(DataComponents.PROFILE, ResolvableProfile.createResolved(new GameProfile(id, "VisitorPing", properties)));
        return head;
    }

    static Identifier findModel(ResourceManager resources, String displayName) {
        String normalized = NAME_SEPARATOR.matcher(displayName.toLowerCase(Locale.ROOT)).replaceAll("_");
        String name = normalized.replaceAll("^_|_$", "");
        if (name.isEmpty()) {
            return null;
        }
        // The pack publishes the base model under this name, even when the tooltip includes the Warped reforge.
        String baseName = name.equals("warped_aspect_of_the_void") ? "aspect_of_the_void" : name;
        var matches = resources.listResources("items/item", id -> id.getNamespace().equals(NAMESPACE)
            && (id.getPath().endsWith("/" + name + ".json") || id.getPath().endsWith("/" + baseName + ".json")));
        return uniqueModel(matches.keySet(), name, baseName);
    }

    private static Identifier uniqueModel(Iterable<Identifier> matches, String name, String baseName) {
        Identifier exact = null;
        Identifier fallback = null;
        boolean ambiguousFallback = false;
        for (Identifier id : matches) {
            if (id.getPath().endsWith("/" + name + ".json")) {
                if (exact != null) {
                    return null;
                }
                exact = id;
            } else if (id.getPath().endsWith("/" + baseName + ".json")) {
                ambiguousFallback |= fallback != null;
                fallback = id;
            }
        }
        Identifier match = exact != null ? exact : ambiguousFallback ? null : fallback;
        if (match == null) {
            return null;
        }
        String path = match.getPath();
        return Identifier.fromNamespaceAndPath(NAMESPACE, path.substring("items/".length(), path.length() - 5));
    }
}
