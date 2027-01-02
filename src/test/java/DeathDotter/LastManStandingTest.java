package DeathDotter;

import com.google.inject.Guice;
import com.google.inject.Injector;
import java.util.EnumSet;
import java.util.List;
import net.runelite.api.Client;
import net.runelite.api.IndexedObjectSet;
import net.runelite.api.Player;
import net.runelite.api.WorldType;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.RenderCallbackManager;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class LastManStandingTest {
  @Test
  public void overlappingPlayerIsVisibleAtFeroxAndHiddenDuringLms() {
    Client client = mock(Client.class);
    WorldView view = mock(WorldView.class);
    Player local = mock(Player.class);
    Player other = mock(Player.class);
    IndexedObjectSet<Player> players = mock();
    when(client.isClientThread()).thenReturn(true);
    when(client.getLocalPlayer()).thenReturn(local);
    when(client.getWorldType()).thenReturn(EnumSet.of(WorldType.LAST_MAN_STANDING));
    doReturn(players).when(view).players();
    when(players.iterator()).thenAnswer(invocation -> List.of(local, other).iterator());
    LocalPoint tile = LocalPoint.fromScene(50, 50, view);
    for (Player player : List.of(local, other)) {
      when(player.getWorldView()).thenReturn(view);
      when(player.getLocalLocation()).thenReturn(tile);
    }

    Injector injector = Guice.createInjector(binder -> {
      binder.bind(Client.class).toInstance(client);
      binder.bind(DeathDotterConfig.class).toInstance(new DeathDotterConfig() {});
    });
    DeathDotterPlugin plugin = injector.getInstance(DeathDotterPlugin.class);
    RenderCallbackManager callbacks = injector.getInstance(RenderCallbackManager.class);
    plugin.startUp();

    when(view.getMapRegions()).thenReturn(new int[] {12344, 12600});
    when(client.getVarbitValue(VarbitID.BR_INGAME)).thenReturn(0);
    assertTrue("Ferox player model", callbacks.addEntity(local, false));
    assertTrue("Ferox player UI", callbacks.addEntity(local, true));

    when(view.getMapRegions()).thenReturn(new int[] {13658});
    when(client.getVarbitValue(VarbitID.BR_INGAME)).thenReturn(1);
    assertFalse("LMS player model", callbacks.addEntity(local, false));
    assertFalse("LMS player UI", callbacks.addEntity(local, true));
    assertTrue("Other player in LMS", callbacks.addEntity(other, false));

    when(client.getVarbitValue(VarbitID.BR_INGAME)).thenReturn(0);
    assertTrue("Match ended with map still loaded", callbacks.addEntity(local, false));
    plugin.shutDown();
  }
}
