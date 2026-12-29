package blazes;
import java.util.*;
import org.geysermc.event.subscribe.Subscribe;
import org.geysermc.geyser.api.entity.custom.CustomEntityDefinition;
import org.geysermc.geyser.api.entity.data.GeyserEntityDataTypes;
import org.geysermc.geyser.api.entity.property.type.*;
import org.geysermc.geyser.api.event.java.ServerSpawnEntityEvent;
import org.geysermc.geyser.api.event.lifecycle.*;
import org.geysermc.geyser.api.extension.Extension;
import org.geysermc.geyser.api.util.Identifier;

/** Shows Bedrock players each new blaze's own body and the knights' big fireball, and lets the plugin tell it what they are doing. Looks 0-3 Burnts, 4-7 knights. */
public class BlazesExtension implements Extension {
    private static final String[] KIND = {"burnt", "knight", "shot"}; private static final int[][] RANGE = {{0, 3}, {4, 7}, {4, 7}}; private static final String[][] SAYS = {{"angry", "blow"}, {"angry", "raise", "blow", "point", "ball", "kick"}, {}};
    private final Map<String, CustomEntityDefinition> body = new HashMap<>(); { for (String k : KIND) body.put(k, CustomEntityDefinition.of(Identifier.of("oddblazes:" + k))); }
    private final Map<String, GeyserIntEntityProperty> look = new HashMap<>(); private GeyserIntEntityProperty yaw, pitch;

    @Subscribe public void onDefine(GeyserDefineEntitiesEvent e) { body.values().forEach(e::register); logger().info("blaze bodies registered"); }
    @Subscribe public void onProperties(GeyserDefineEntityPropertiesEvent e) {
        var p = System.getProperties();
        for (int i = 0; i < 3; i++) {
            Identifier id = Identifier.of("oddblazes:" + KIND[i]); String k = "oddblazes." + KIND[i] + "."; var l = e.registerIntegerProperty(id, Identifier.of("blazes:look"), RANGE[i][0], RANGE[i][1], RANGE[i][0]); look.put(KIND[i], l); p.put(k + "look", l);
            for (String n : SAYS[i]) p.put(k + n, e.registerBooleanProperty(id, Identifier.of("blazes:" + n), false));
        }
        yaw = e.registerIntegerProperty(Identifier.of("oddblazes:shot"), Identifier.of("blazes:yaw"), -180, 180, 0); pitch = e.registerIntegerProperty(Identifier.of("oddblazes:shot"), Identifier.of("blazes:pitch"), -90, 90, 0);
        logger().info("blaze properties registered");
    }
    @Subscribe public void onSpawn(ServerSpawnEntityEvent e) {
        if (!(System.getProperties().get("oddblazes.ids") instanceof Map<?, ?> ids && ids.get(e.uuid()) instanceof int[] v)) return;
        String kind = e.entityType().identifier().path().equals("blaze") ? v[0] < 4 ? "burnt" : "knight" : "shot"; e.definition(body.get(kind));
        e.preSpawnConsumer(z -> { z.override(GeyserEntityDataTypes.SCALE, 1f); z.updatePropertiesBatched(u -> { u.update(look.get(kind), v[0]); if (kind.equals("shot")) { u.update(yaw, v[1]); u.update(pitch, v[2]); } }); });
    }
}
