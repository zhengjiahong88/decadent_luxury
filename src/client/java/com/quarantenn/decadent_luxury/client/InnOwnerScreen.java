package com.quarantenn.decadent_luxury.client;

import com.quarantenn.decadent_luxury.inn.InnOwnerGuiNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class InnOwnerScreen extends Screen {
    private static final int
            GAP = 16,
            LIST_WIDTH = 128,
            SCROLLBAR_WIDTH = 8,
            FIELD_HEIGHT = 16,
            FIELD_LEFT = LIST_WIDTH + 2 * GAP,
            SMALL_FIELD_WIDTH = 64,
            SMALL_FIELD_STRIDE = SMALL_FIELD_WIDTH + GAP,
            MAX_VISIBLE_ROOMS = 12,
            ROOM_LIST_TOP = 3 * GAP;

    private final UUID innId;
    private String innName;
    private final long balance;
    private final boolean open;
    private final List<InnOwnerGuiNetworking.RoomEntry> rooms;
    private final List<InnOwnerGuiNetworking.GroupEntry> groups;
    private InnOwnerGuiNetworking.RoomEntry selectedRoom;
    private Field innNameField, nameField, introductionField, priceField, bedField, groupField, groupNameField;
    private int indexY, lineY, roomScrollOffset;
    private boolean closing;

    public InnOwnerScreen(UUID innId, String innName, long balance, boolean open, List<InnOwnerGuiNetworking.RoomEntry> rooms, List<InnOwnerGuiNetworking.GroupEntry> groups) {
        super(Text.literal("客棧房務簿"));
        this.innId = innId;
        this.innName = innName;
        this.balance = balance;
        this.open = open;
        this.rooms = new ArrayList<>(rooms);
        this.groups = groups;
        selectedRoom = rooms.isEmpty() ? null : rooms.getFirst();
    }

    private int getGapY() {
        return 2 * ++indexY * GAP;
    }

    @Override
    protected void init() {
        indexY = 0;
        clampRoomScrollOffset();
        clearChildren();

        int rowY = ROOM_LIST_TOP, endIndex = roomScrollOffset + getVisibleRoomCount();
        if (endIndex > rooms.size()) endIndex = rooms.size();
        for (int index = roomScrollOffset; index < endIndex; ++index) {
            InnOwnerGuiNetworking.RoomEntry room = rooms.get(index);
            addDrawableChild(ButtonWidget.builder(Text.literal("#" + room.roomId() + " " + room.name()), button -> {
                saveSelectedRoom();
                selectedRoom = findRoomEntry(room.roomId());
                clearAndInit();
            }).dimensions(GAP, rowY, LIST_WIDTH - SCROLLBAR_WIDTH - 2, GAP).build());
            rowY += GAP;
        }

        int innNameWidth = 3 * SMALL_FIELD_WIDTH + 2 * GAP;
        innNameField = new Field((width - innNameWidth) / 2, GAP, innNameWidth, "店名", innName);
        addDrawableChild(ButtonWidget.builder(Text.literal(open ? "營業中" : "未營業"), button -> {
            saveCurrentData();
            ClientPlayNetworking.send(new InnOwnerGuiNetworking.ToggleOpenPayload(innId));
        }).dimensions(innNameField.getX() - SMALL_FIELD_WIDTH - GAP, GAP, SMALL_FIELD_WIDTH, FIELD_HEIGHT).build());
        int withdrawX = innNameField.getX() + innNameField.getWidth() + GAP;
        addDrawableChild(ButtonWidget.builder(Text.literal("提款"), button -> {
            saveCurrentData();
            ClientPlayNetworking.send(new InnOwnerGuiNetworking.WithdrawStackPayload(innId));
        }).dimensions(withdrawX, GAP, SMALL_FIELD_WIDTH, FIELD_HEIGHT).build());
        indexY = 1;
        if (selectedRoom != null) {
            nameField = new Field("房名", selectedRoom.name());
            introductionField = new Field("簡介", selectedRoom.introduction());
            ++indexY;
            priceField = new Field("房價", selectedRoom.price(), 0);
            bedField = new Field("床數", selectedRoom.bedNumber(), 1);
            groupField = new Field("組別", selectedRoom.groupId(), 2);
        } else {
            ++indexY;
        }
        if (selectedRoom != null) {
            addDrawableChild(ButtonWidget.builder(Text.literal("刪客房"), button -> {
                ClientPlayNetworking.send(new InnOwnerGuiNetworking.DeleteRoomPayload(innId, selectedRoom.roomId()));
                closing = true;
                close();
            }).dimensions(groupField.getX(), groupField.getY() + FIELD_HEIGHT + GAP, SMALL_FIELD_WIDTH, FIELD_HEIGHT).build());
        }
        lineY = getGapY();
        groupNameField = new Field(FIELD_LEFT, lineY + groups.size() * GAP / 2 + GAP, 2 * SMALL_FIELD_WIDTH, "組別名稱", "");
        addDrawableChild(ButtonWidget.builder(Text.literal("+"), button -> {
            saveCurrentData();
            ClientPlayNetworking.send(new InnOwnerGuiNetworking.AddGroupPayload(innId, groupNameField.getText().trim()));
        }).dimensions(groupNameField.getX() + groupNameField.getWidth() + GAP / 2, groupNameField.getY(), FIELD_HEIGHT, FIELD_HEIGHT).build());
    }

    private void saveCurrentData() {
        if (selectedRoom == null) {
            saveInnName();
            return;
        }
        saveSelectedRoom();
    }

    private void saveInnName() {
        innName = innNameField.getText().trim();
        ClientPlayNetworking.send(new InnOwnerGuiNetworking.UpdateInnNamePayload(innId, innName));
    }

    private void saveSelectedRoom() {
        if (selectedRoom == null) {
            saveInnName();
            return;
        }
        innName = innNameField.getText().trim();
        String roomName = nameField.getText().trim();
        if (roomName.isBlank()) {
            roomName = selectedRoom.name();
        }
        String introduction = introductionField.getText().trim();
        int price = parseIntOr(priceField.getText(), selectedRoom.price());
        int bedNumber = parseIntOr(bedField.getText(), selectedRoom.bedNumber());
        if (bedNumber < 1) {
            bedNumber = selectedRoom.bedNumber();
        }
        int groupId = parseIntOr(groupField.getText(), selectedRoom.groupId());
        InnOwnerGuiNetworking.RoomEntry updatedRoom = new InnOwnerGuiNetworking.RoomEntry(selectedRoom.roomId(), roomName, introduction, price, bedNumber, groupId);
        updateLocalRoom(updatedRoom);
        ClientPlayNetworking.send(new InnOwnerGuiNetworking.UpdateRoomPayload(innId, innName, updatedRoom.roomId(), updatedRoom.name(), updatedRoom.introduction(), updatedRoom.price(), updatedRoom.bedNumber(), updatedRoom.groupId()));
    }

    private InnOwnerGuiNetworking.RoomEntry findRoomEntry(int roomId) {
        for (InnOwnerGuiNetworking.RoomEntry room : rooms) if (room.roomId() == roomId) return room;
        return selectedRoom;
    }

    private void updateLocalRoom(InnOwnerGuiNetworking.RoomEntry updatedRoom) {
        for (int index = 0; index < rooms.size(); ++index) {
            if (rooms.get(index).roomId() == updatedRoom.roomId()) {
                rooms.set(index, updatedRoom);
                selectedRoom = updatedRoom;
                return;
            }
        }
        selectedRoom = updatedRoom;
    }

    private static int parseIntOr(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);

        drawRoomScrollbar(context);
        innNameField.draw(context);
        int balanceX = innNameField.getX() + innNameField.getWidth() + GAP + SMALL_FIELD_WIDTH + GAP / 2;
        context.drawTextWithShadow(textRenderer, Text.literal("帳上：" + balance + " 枚銀兩"), balanceX + SMALL_FIELD_WIDTH, GAP + 4, 0xFFA0A0A0);
        if (selectedRoom == null) {
            context.drawTextWithShadow(textRenderer, Text.literal("尚無客房。請先新增組別，再用組別設定槌敲告示牌登記客房。"), FIELD_LEFT, 5 * GAP, 0xFFA0A0A0);
        } else {
            nameField.draw(context);
            introductionField.draw(context);
            priceField.draw(context);
            bedField.draw(context);
            groupField.draw(context);
        }
        if (groups.isEmpty()) {
            context.drawTextWithShadow(textRenderer, Text.literal("尚無組別"), FIELD_LEFT, lineY, 0xFFA0A0A0);
        } else {
            int y = lineY;
            for (InnOwnerGuiNetworking.GroupEntry group : groups) {
                context.drawTextWithShadow(textRenderer, Text.literal("#" + group.groupId() + " " + group.name()), FIELD_LEFT, y, 0xFFA0A0A0);
                y += GAP / 2;
            }
        }
        groupNameField.draw(context);
    }

    private void drawRoomScrollbar(DrawContext context) {
        int visible = getVisibleRoomCount();
        if (rooms.size() <= visible) {
            return;
        }

        int trackX = GAP + LIST_WIDTH - SCROLLBAR_WIDTH,
                trackTop = ROOM_LIST_TOP,
                trackHeight = MAX_VISIBLE_ROOMS * GAP,
                thumbHeight = trackHeight * visible / rooms.size();
        if (thumbHeight < 12) thumbHeight = 12;
        var thumbY = trackTop + (trackHeight - thumbHeight) * roomScrollOffset / (rooms.size() - visible);
        context.fill(trackX, trackTop, trackX + SCROLLBAR_WIDTH, trackTop + trackHeight, 0xAA202020);
        context.fill(trackX, thumbY, trackX + SCROLLBAR_WIDTH, thumbY + thumbHeight, 0xFFE0E0E0);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseX >= GAP && mouseX <= GAP + LIST_WIDTH) {
            int oldOffset = roomScrollOffset;
            roomScrollOffset -= (int) Math.signum(verticalAmount);
            clampRoomScrollOffset();
            if (roomScrollOffset != oldOffset) {
                saveSelectedRoom();
                clearAndInit();
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void close() {
        if (!closing) saveCurrentData();
        super.close();
    }

    private int getVisibleRoomCount() {
        return MAX_VISIBLE_ROOMS;
    }

    private void clampRoomScrollOffset() {
        int maxOffset = rooms.size() - getVisibleRoomCount();
        if (maxOffset < 0) {
            maxOffset = 0;
        }
        if (roomScrollOffset < 0) {
            roomScrollOffset = 0;
        }
        if (roomScrollOffset > maxOffset) {
            roomScrollOffset = maxOffset;
        }
    }

    class Field extends TextFieldWidget {
        private final String label;

        private Field(int x, int y, int width, String label, String initialText) {
            super(textRenderer, x, y, width, FIELD_HEIGHT, Text.literal(label));
            this.label = label;
            setText(initialText);
            addDrawableChild(this);
        }

        private Field(String label, String initialText) {
            this(FIELD_LEFT, getGapY(), 3 * SMALL_FIELD_WIDTH + 2 * GAP, label, initialText);
        }

        private Field(String label, int initialNumber, int index) {
            this(FIELD_LEFT + index * SMALL_FIELD_STRIDE, 2 * indexY * GAP, SMALL_FIELD_WIDTH, label, Integer.toString(initialNumber));
            setTextPredicate(value -> value.isBlank() || value.matches("\\d+"));
        }

        protected void draw(DrawContext context) {
            context.drawTextWithShadow(textRenderer, Text.literal(label), getX(), getY() - GAP / 2, 0xFFFFFFFF);
        }
    }
}
