package DeathDotter;

import com.google.inject.Guice;
import java.util.EnumSet;
import java.util.List;
import net.runelite.api.Client;
import net.runelite.api.IndexedObjectSet;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.WorldType;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.gameval.NpcID;
import net.runelite.client.callback.RenderCallbackManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.events.ConfigChanged;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class PeteKayerTest {
  private final DeathDotterPlugin plugin = new DeathDotterPlugin();
  private final DeathDotterConfig config = mock(DeathDotterConfig.class, CALLS_REAL_METHODS);
  private final EventBus events = new EventBus(error -> { throw new AssertionError(error); });
  private final RenderCallbackManager renderer = new RenderCallbackManager();
  private final Player local = mock(Player.class);
  private final NPC npc = mock(NPC.class);
  private final WorldView view = mock(WorldView.class);
  private final LocalPoint tile = LocalPoint.fromScene(50, 50, view);

  @Before
  public void setUp() {
    Client client = mock(Client.class);
    IndexedObjectSet<Player> players = mock();
    when(client.isClientThread()).thenReturn(true);
    when(client.getLocalPlayer()).thenReturn(local);
    when(client.getWorldType()).thenReturn(EnumSet.noneOf(WorldType.class));
    when(view.getMapRegions()).thenReturn(new int[0]);
    doReturn(players).when(view).players();
    when(players.iterator()).thenAnswer(invocation -> List.of(local).iterator());
    when(local.getWorldView()).thenReturn(view);
    when(local.getLocalLocation()).thenReturn(tile);
    when(npc.getWorldView()).thenReturn(view);
    when(npc.getLocalLocation()).thenReturn(tile);

    Guice.createInjector(binder -> {
      binder.bind(Client.class).toInstance(client);
      binder.bind(DeathDotterConfig.class).toInstance(config);
      binder.bind(RenderCallbackManager.class).toInstance(renderer);
    }).injectMembers(plugin);
    plugin.startUp();
    events.register(plugin);
  }

  @Test
  public void hidesOnlyTheLocalPlayerDuringOverlapOutsideNormalActiveAreas() {
    when(npc.getId()).thenReturn(NpcID.PVPTUT_EXPERT_BOSS_RANGED);
    events.post(new NpcSpawned(npc));
    assertFalse(renderer.addEntity(local, false));
    assertFalse(renderer.addEntity(local, true));
    assertTrue(renderer.addEntity(npc, false));
    assertTrue(renderer.addEntity(npc, true));

    when(config.hide2D()).thenReturn(false);
    refreshConfig();
    assertFalse(renderer.addEntity(local, false));
    assertTrue(renderer.addEntity(local, true));

    when(npc.getLocalLocation()).thenReturn(tile.dx(Perspective.LOCAL_TILE_SIZE));
    assertTrue(renderer.addEntity(local, false));
    when(npc.getLocalLocation()).thenReturn(tile);
    when(npc.getWorldView()).thenReturn(mock(WorldView.class));
    assertTrue(renderer.addEntity(local, false));
  }

  @Test
  public void alwaysActiveOverridesTheFightSettingButStillIgnoresOtherNpcs() {
    when(config.activeInPeteKayer()).thenReturn(false);
    refreshConfig();
    when(npc.getId()).thenReturn(NpcID.PVPTUT_EXPERT_BOSS_MAGIC);
    events.post(new NpcSpawned(npc));
    assertTrue(renderer.addEntity(local, false));

    when(config.alwaysActive()).thenReturn(true);
    refreshConfig();
    assertFalse(renderer.addEntity(local, false));
    changeForm(NpcID.PVPTUT_FREEZE_NPC);
    assertTrue(renderer.addEntity(local, false));
  }

  @Test
  public void tracksCombatFormsAcrossNpcChangesAndDespawn() {
    when(npc.getId()).thenReturn(NpcID.PVPTUT_TUTOR);
    events.post(new NpcSpawned(npc));
    assertTrue(renderer.addEntity(local, false));
    changeForm(NpcID.PVPTUT_MEDIUM_BOSS_MAGIC);
    assertFalse(renderer.addEntity(local, false));
    changeForm(NpcID.PVPTUT_MEDIUM_BOSS_MORE_MAGIC_THAN_RANGED);
    assertFalse(renderer.addEntity(local, false));
    changeForm(NpcID.PVPTUT_BOSS_TUTOR);
    assertTrue(renderer.addEntity(local, false));
    changeForm(NpcID.PVPTUT_EXPERT_BOSS_MAGIC_MISTAKE);
    assertFalse(renderer.addEntity(local, false));
    events.post(new NpcDespawned(npc));
    assertTrue(renderer.addEntity(local, false));
  }

  private void changeForm(int id) {
    when(npc.getId()).thenReturn(id);
    events.post(new NpcChanged(npc, null));
  }

  private void refreshConfig() {
    ConfigChanged changed = new ConfigChanged();
    changed.setGroup(DeathDotterConfig.GROUP);
    events.post(changed);
  }
}
