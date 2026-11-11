package net.momirealms.craftengine.bukkit.entity.furniture.behavior.sign;

import net.momirealms.craftengine.core.entity.furniture.Furniture;
import net.momirealms.craftengine.core.entity.furniture.FurnitureDefinition;
import net.momirealms.craftengine.core.entity.furniture.behavior.FurnitureBehaviorFactory;
import net.momirealms.craftengine.core.entity.furniture.behavior.FurnitureBehaviorTemplate;
import net.momirealms.craftengine.core.entity.furniture.behavior.FurnitureController;
import net.momirealms.craftengine.core.plugin.config.ConfigSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Furniture behavior {@code btc:writable_sign}: stores the text of a sign in the furniture's own data and
 * shows it with virtual text displays. It carries no player-facing text and no gameplay rule; reading and
 * writing go through {@link WritableSignController}.
 * <p>
 * YAML, one layout per furniture variant (see {@link SignLayout}):
 * <pre>
 * behavior:
 *   type: btc:writable_sign
 *   variants:
 *     ground:
 *       front: { position: 0,0.9,0.05, scale: 0.5,0.5,0.5, line_width: 120, view_range: 0.5 }
 *       back:  { position: 0,0.9,-0.05, scale: 0.5,0.5,0.5, line_width: 120, view_range: 0.5 }
 *     wall:
 *       front: { position: 0,0,0.05 }
 * </pre>
 */
public final class WritableSignBehaviorTemplate extends FurnitureBehaviorTemplate {
    public static final FurnitureBehaviorFactory<WritableSignBehaviorTemplate> FACTORY = new Factory();
    private final Map<String, SignLayout> layouts;

    private WritableSignBehaviorTemplate(FurnitureDefinition furniture, Map<String, SignLayout> layouts) {
        super(furniture);
        this.layouts = layouts;
    }

    /** @return the layout of that variant, or {@code null} when the variant draws no text */
    public @Nullable SignLayout layout(@NotNull String variantName) {
        return this.layouts.get(variantName);
    }

    @Override
    public FurnitureController createController(Furniture furniture) {
        return new WritableSignController(furniture, this);
    }

    private static final class Factory implements FurnitureBehaviorFactory<WritableSignBehaviorTemplate> {
        @Override
        public WritableSignBehaviorTemplate create(FurnitureDefinition furniture, ConfigSection section) {
            ConfigSection variants = section.getNonNullSection("variants");
            Map<String, SignLayout> layouts = new HashMap<>();
            for (String variantName : variants.keySet()) {
                layouts.put(variantName, SignLayout.fromConfig(variants.getNonNullSection(variantName)));
            }
            return new WritableSignBehaviorTemplate(furniture, Map.copyOf(layouts));
        }
    }
}
