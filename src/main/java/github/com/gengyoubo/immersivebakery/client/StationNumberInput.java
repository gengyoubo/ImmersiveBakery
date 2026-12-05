package github.com.gengyoubo.immersivebakery.client;

import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.ScreenOverlay;
import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.event.SceneEvent;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/** Edits a station's numeric readout without leaving its scene. */
final class StationNumberInput implements StationBehavior, ScreenOverlay {
    private static final int WIDTH = 58;
    private static final int HEIGHT = 18;

    private final String control;
    private final String action;
    private final String nodeId;
    private final IntPredicate accepts;
    private final IntFunction<String> label;
    private final Component hint;
    private final Component invalidValue;
    private StationView editing;
    private EditBox field;
    private boolean invalid;

    StationNumberInput(String control, String action, IntPredicate accepts, IntFunction<String> label, Component hint, Component invalidValue) {
        this.control = control;
        this.action = action;
        nodeId = control + "_input";
        this.accepts = accepts;
        this.label = label;
        this.hint = hint;
        this.invalidValue = invalidValue;
    }

    @Override
    public void onSceneReady(StationView view) {
        view.node(control).ifPresent(node -> node.setTooltip(hint));
        view.node(nodeId).ifPresent(node -> {
            node.setTooltip(hint);
            node.setPainter((pose, buffers, light) -> {
                if (field == null) {
                    OvenPanel.drawLabel(pose, buffers, label.apply(current(view)), 0.2F,
                            node.isHovered() ? 0xD0504232 : 0xB02B2927);
                }
            });
        });
    }

    @Override
    public void onEvent(StationView view, SceneEvent event) {
        if (event instanceof SceneEvent.Click click) {
            click(view, click.node(), click.button());
        }
    }

    @Override
    public boolean onItemClick(StationView view, String node, ItemStack stack, int button, boolean shift) {
        return click(view, node, button);
    }

    private boolean click(StationView view, String node, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || (!nodeId.equals(node) && !control.equals(node)) || field != null) {
            return false;
        }
        EditBox input = new EditBox(Minecraft.getInstance().font, 0, 0, WIDTH, HEIGHT, hint);
        input.setMaxLength(9);
        input.setFilter(text -> text.chars().allMatch(character -> character >= '0' && character <= '9'));
        input.setValue(Integer.toString(current(view)));
        input.setFocused(true);
        input.moveCursorToEnd();
        input.setHighlightPos(0);
        input.setResponder(text -> invalid = false);
        field = input;
        editing = view;
        view.showOverlay(this);
        return true;
    }

    @Override
    public void tick(StationView view) {
        if (field != null) {
            field.tick();
        }
    }

    @Override
    public boolean onKey(StationView view, int key, int scanCode, int modifiers) {
        if (field == null) {
            return false;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            editing.showOverlay(null);
        } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            String text = field.getValue();
            int value = text.isEmpty() ? -1 : Integer.parseInt(text);
            if (!accepts.test(value)) {
                invalid = true;
                return true;
            }
            if (value != current(editing)) {
                CompoundTag data = new CompoundTag();
                data.putInt(control, value);
                editing.sendAction(action, data);
            }
            editing.showOverlay(null);
        } else {
            field.keyPressed(key, scanCode, modifiers);
        }
        return true;
    }

    @Override
    public boolean onChar(StationView view, char character, int modifiers) {
        if (field == null) {
            return false;
        }
        field.charTyped(character, modifiers);
        return true;
    }

    @Override
    public boolean beside() {
        // FocusScreen forwards keyboard input to the station only for a beside overlay.
        return true;
    }

    @Override
    public boolean contains(double mouseX, double mouseY) {
        return field != null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (field.isMouseOver(mouseX, mouseY)) {
            field.mouseClicked(mouseX, mouseY, button);
        } else {
            editing.showOverlay(null);
        }
        return true;
    }

    @Override
    public void onClosed() {
        field = null;
        editing = null;
        invalid = false;
    }

    @Override
    public void onClose(StationView view) {
        onClosed();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (field == null) {
            return;
        }
        Vector2f at = editing.node(nodeId).flatMap(node -> {
            Vector3f center = node.scenePosition();
            return DiegesisClient.toScreen(editing.toWorld(center.x, center.y, center.z));
        }).orElseGet(() -> new Vector2f(graphics.guiWidth() / 2.0F, graphics.guiHeight() / 2.0F));
        int x = Mth.clamp(Math.round(at.x) - WIDTH / 2, 0, Math.max(0, graphics.guiWidth() - WIDTH));
        int y = Mth.clamp(Math.round(at.y) - HEIGHT / 2, 0, Math.max(0, graphics.guiHeight() - HEIGHT));
        field.setX(x);
        field.setY(y);
        field.setTextColor(invalid ? 0xFFFF7777 : 0xFFF2EDE4);
        field.render(graphics, mouseX, mouseY, partialTick);
        if (invalid) {
            graphics.renderTooltip(Minecraft.getInstance().font, invalidValue, x + WIDTH / 2, y + HEIGHT + 4);
        }
    }

    private int current(StationView view) {
        return Math.round(view.state().getControl(control));
    }
}
