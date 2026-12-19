package br.anchor;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.RespawnAnchor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class AnchorDanoPlugin extends JavaPlugin implements Listener {

    /** Anchor carregada que acabou de ser clicada (vai explodir neste mesmo tick). */
    private record Mark(UUID world, double x, double y, double z, int tick) {
    }

    private final List<Mark> marks = new ArrayList<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Bukkit.getPluginManager().registerEvents(this, this);
    }

    // LOWEST: roda antes de tudo (inclusive antes de outros plugins que explodem a anchor)
    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (b == null || b.getType() != Material.RESPAWN_ANCHOR) {
            return;
        }
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (b.getWorld().isRespawnAnchorWorks()) {
            return; // no Nether a anchor nao explode
        }
        RespawnAnchor ra = (RespawnAnchor) b.getBlockData();
        if (ra.getCharges() < 1) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        marks.removeIf(m -> now - m.tick() > 1);
        marks.add(new Mark(b.getWorld().getUID(), b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, now));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (marks.isEmpty()) {
            return;
        }
        if (e.getCause() != DamageCause.BLOCK_EXPLOSION && e.getCause() != DamageCause.ENTITY_EXPLOSION) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        marks.removeIf(m -> now - m.tick() > 1);

        Location l = e.getEntity().getLocation();
        double r = getConfig().getDouble("raio", 12);
        double mult = getConfig().getDouble("multiplicador", 2.0);
        for (Mark m : marks) {
            if (!m.world().equals(l.getWorld().getUID())) {
                continue;
            }
            double dx = l.getX() - m.x();
            double dy = l.getY() - m.y();
            double dz = l.getZ() - m.z();
            if (dx * dx + dy * dy + dz * dz <= r * r) {
                e.setDamage(e.getDamage() * mult);
                return;
            }
        }
    }
}
