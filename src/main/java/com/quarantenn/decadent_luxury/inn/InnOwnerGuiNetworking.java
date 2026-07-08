package com.quarantenn.decadent_luxury.inn;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import com.quarantenn.decadent_luxury.SettingHammerItem;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class InnOwnerGuiNetworking {
    private static final Text NO_PERMISSION = Text.literal("只有客棧東家才能更動客棧。");

    public static void registerServer() {
        PayloadTypeRegistry.playC2S().register(OpenRequestPayload.ID, OpenRequestPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(UpdateInnNamePayload.ID, UpdateInnNamePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(UpdateRoomPayload.ID, UpdateRoomPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(DeleteRoomPayload.ID, DeleteRoomPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(AddGroupPayload.ID, AddGroupPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ToggleOpenPayload.ID, ToggleOpenPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(WithdrawStackPayload.ID, WithdrawStackPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(OpenScreenPayload.ID, OpenScreenPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(OpenRequestPayload.ID, (payload, context) ->
                context.server().execute(() -> showBookMenu(context.player())));
        ServerPlayNetworking.registerGlobalReceiver(UpdateInnNamePayload.ID, (payload, context) ->
                context.server().execute(() -> updateInnName(context.player(), payload)));
        ServerPlayNetworking.registerGlobalReceiver(UpdateRoomPayload.ID, (payload, context) ->
                context.server().execute(() -> updateRoom(context.player(), payload)));
        ServerPlayNetworking.registerGlobalReceiver(DeleteRoomPayload.ID, (payload, context) ->
                context.server().execute(() -> deleteRoom(context.player(), payload)));
        ServerPlayNetworking.registerGlobalReceiver(AddGroupPayload.ID, (payload, context) ->
                context.server().execute(() -> addGroup(context.player(), payload)));
        ServerPlayNetworking.registerGlobalReceiver(ToggleOpenPayload.ID, (payload, context) ->
                context.server().execute(() -> toggleOpen(context.player(), payload)));
        ServerPlayNetworking.registerGlobalReceiver(WithdrawStackPayload.ID, (payload, context) ->
                context.server().execute(() -> withdrawStack(context.player(), payload)));
    }

    private static void showBookMenu(ServerPlayerEntity player) {
        Inn inn = InnManager.getInnOwnedBy(player.getEntityWorld(), player).orElse(null);
        if (inn == null) {
            player.sendMessage(Text.literal("東家名下尚無客棧。請先立下招牌：/inn create <店名>"), false);
            return;
        }
        if (!InnManager.canManage(player, inn)) {
            player.sendMessage(NO_PERMISSION, false);
            return;
        }
        player.sendMessage(Text.literal("帳上尚有 " + inn.getBalance() + " 枚銀兩。"), false);
        InnStaffSummary.send(player, inn);
        if (inn.getRooms().isEmpty()) {
            player.sendMessage(Text.literal("本店尚無客房。請先以組別槌敲寫有房號的告示牌登記客房。"), false);
            return;
        }
        ServerPlayNetworking.send(player, OpenScreenPayload.fromInn(inn));
    }

    private static void updateInnName(ServerPlayerEntity player, UpdateInnNamePayload payload) {
        Inn inn = innOrMessage(player, payload.innId());
        if (inn == null) {
            return;
        }
        if (payload.innName().isBlank()) {
            player.sendMessage(Text.literal("店名不可空白。"), false);
            return;
        }

        inn.setName(payload.innName().trim());
        InnPersistentState.get(player.getEntityWorld()).markDirty();
    }

    private static void updateRoom(ServerPlayerEntity player, UpdateRoomPayload payload) {
        Inn inn = InnPersistentState.get(player.getEntityWorld()).getInn(payload.innId()).orElse(null);
        if (inn == null) {
            player.sendMessage(Text.literal("客棧名冊已失，客房無從更動。"), false);
            return;
        }
        if (!InnManager.canManage(player, inn)) {
            player.sendMessage(NO_PERMISSION, false);
            return;
        }

        InnRoom room = inn.getRoom(payload.roomId()).orElse(null);
        if (room == null) {
            player.sendMessage(Text.literal("本店並無第 " + payload.roomId() + " 號客房。"), false);
            return;
        }
        if (payload.name().isBlank()) {
            player.sendMessage(Text.literal("房名不可空白。"), false);
            return;
        }
        if (payload.price() < 0) {
            player.sendMessage(Text.literal("房錢不可為負。"), false);
            return;
        }
        if (payload.bedNumber() < 1) {
            player.sendMessage(Text.literal("床位數至少須為一。"), false);
            return;
        }
        if (payload.innName().isBlank()) {
            player.sendMessage(Text.literal("店名不可空白。"), false);
            return;
        }
        if (payload.groupId() <= 0 || inn.getRoomGroup(payload.groupId()).isEmpty()) {
            player.sendMessage(Text.literal("客房必須歸入既有房間組別。"), false);
            return;
        }

        inn.setName(payload.innName().trim());
        room.setRoomName(payload.name().trim());
        room.setIntroduction(payload.introduction().trim());
        room.setPrice(payload.price());
        room.setBedNumber(payload.bedNumber());
        room.setGroupId(payload.groupId());
        InnPersistentState.get(player.getEntityWorld()).markDirty();
    }

    private static void deleteRoom(ServerPlayerEntity player, DeleteRoomPayload payload) {
        Inn inn = InnPersistentState.get(player.getEntityWorld()).getInn(payload.innId()).orElse(null);
        if (inn == null) {
            player.sendMessage(Text.literal("客棧名冊已失，客房無從刪除。"), false);
            return;
        }
        if (!InnManager.canManage(player, inn)) {
            player.sendMessage(NO_PERMISSION, false);
            return;
        }

        InnRoom room = inn.getRoom(payload.roomId()).orElse(null);
        if (room == null) {
            player.sendMessage(Text.literal("本店並無第 " + payload.roomId() + " 號客房。"), false);
            return;
        }
        if (room.getState() == RoomState.OCCUPIED) {
            player.sendMessage(Text.literal("第 " + room.getRoomId() + " 號尚有客人下榻，不能刪除。"), false);
            return;
        }

        inn.getRooms().remove(room);
        InnPersistentState.get(player.getEntityWorld()).markDirty();
        player.sendMessage(Text.literal("第 " + room.getRoomId() + " 號客房已自名冊撤下。"), false);
        if (!inn.getRooms().isEmpty()) {
            ServerPlayNetworking.send(player, OpenScreenPayload.fromInn(inn));
        }
    }

    private static void addGroup(ServerPlayerEntity player, AddGroupPayload payload) {
        Inn inn = innOrMessage(player, payload.innId());
        if (inn == null) {
            return;
        }

        String name = payload.name().trim();
        if (name.isBlank()) {
            player.sendMessage(Text.literal("組別名稱不可空白。"), false);
            return;
        }

        InnRoomGroup group = InnRoomGroup.create(inn.nextRoomGroupId(), name);
        inn.getRoomGroups().add(group);
        InnPersistentState.get(player.getEntityWorld()).markDirty();
        giveItem(player, SettingHammerItem.createGroupHammer(inn, group));
        player.sendMessage(Text.literal("房間組別已立，第 " + group.getGroupId() + " 組：「" + group.getGroupName() + "」。"), false);
        ServerPlayNetworking.send(player, OpenScreenPayload.fromInn(inn));
    }

    private static void toggleOpen(ServerPlayerEntity player, ToggleOpenPayload payload) {
        Inn inn = innOrMessage(player, payload.innId());
        if (inn == null) {
            return;
        }

        if (inn.isOpen()) {
            inn.setOpen(false);
            player.sendMessage(Text.literal("客棧已打烊，今夜不再迎客。"), false);
        } else {
            var failure = InnManager.getOpenFailure(inn);
            if (failure.isPresent()) {
                player.sendMessage(Text.literal("尚不可開張：" + failure.get()), false);
                return;
            }
            inn.setOpen(true);
            player.sendMessage(Text.literal("客棧開張，四方來客皆可投宿。"), false);
        }
        InnPersistentState.get(player.getEntityWorld()).markDirty();
        ServerPlayNetworking.send(player, OpenScreenPayload.fromInn(inn));
    }

    private static void withdrawStack(ServerPlayerEntity player, WithdrawStackPayload payload) {
        Inn inn = innOrMessage(player, payload.innId());
        if (inn == null) {
            return;
        }
        int amount = 64;
        if (inn.getBalance() < amount) {
            player.sendMessage(Text.literal("帳上銀兩不足，現有 " + inn.getBalance() + " 枚。"), false);
            return;
        }
        if (!inn.removeBalance(amount)) {
            player.sendMessage(Text.literal("帳上銀兩不足。"), false);
            return;
        }

        InnEconomy.giveEmeralds(player, amount);
        InnLedgerService.recordWithdraw(player.getEntityWorld(), inn);
        InnPersistentState.get(player.getEntityWorld()).markDirty();
        player.sendMessage(Text.literal("已提取 64 枚銀兩，帳上尚餘 " + inn.getBalance() + " 枚。"), false);
        ServerPlayNetworking.send(player, OpenScreenPayload.fromInn(inn));
    }

    private static Inn innOrMessage(ServerPlayerEntity player, UUID innId) {
        Inn inn = InnPersistentState.get(player.getEntityWorld()).getInn(innId).orElse(null);
        if (inn == null) {
            player.sendMessage(Text.literal("客棧名冊已失。"), false);
            return null;
        }
        if (!InnManager.canManage(player, inn)) {
            player.sendMessage(NO_PERMISSION, false);
            return null;
        }
        return inn;
    }

    private static void giveItem(ServerPlayerEntity player, ItemStack stack) {
        if (!player.getInventory().insertStack(stack)) player.dropItem(stack, false);
    }

    public record OpenRequestPayload() implements CustomPayload {
        public static final CustomPayload.Id<OpenRequestPayload> ID = new CustomPayload.Id<>(Identifier.of(InnMod.MOD_ID, "owner_gui_open"));
        public static final PacketCodec<RegistryByteBuf, OpenRequestPayload> CODEC = CustomPayload.codecOf(
                (payload, buf) -> {
                },
                buf -> new OpenRequestPayload()
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record UpdateInnNamePayload(UUID innId, String innName) implements CustomPayload {
        public static final CustomPayload.Id<UpdateInnNamePayload> ID = new CustomPayload.Id<>(Identifier.of(InnMod.MOD_ID, "owner_gui_update_inn_name"));
        public static final PacketCodec<RegistryByteBuf, UpdateInnNamePayload> CODEC = CustomPayload.codecOf(UpdateInnNamePayload::write, UpdateInnNamePayload::read);

        private static void write(UpdateInnNamePayload payload, PacketByteBuf buf) {
            buf.writeUuid(payload.innId());
            buf.writeString(payload.innName());
        }

        private static UpdateInnNamePayload read(PacketByteBuf buf) {
            return new UpdateInnNamePayload(buf.readUuid(), buf.readString());
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record RoomEntry(int roomId, String name, String introduction, int price, int bedNumber, int groupId) {
        private static RoomEntry fromRoom(InnRoom room) {
            return new RoomEntry(room.getRoomId(), room.getRoomName(), room.getIntroduction(), room.getPrice(), room.getBedNumber(), room.getGroupId());
        }

        private static void write(PacketByteBuf buf, RoomEntry entry) {
            buf.writeVarInt(entry.roomId());
            buf.writeString(entry.name());
            buf.writeString(entry.introduction());
            buf.writeVarInt(entry.price());
            buf.writeVarInt(entry.bedNumber());
            buf.writeVarInt(entry.groupId());
        }

        private static RoomEntry read(PacketByteBuf buf) {
            return new RoomEntry(buf.readVarInt(), buf.readString(), buf.readString(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        }
    }

    public record GroupEntry(int groupId, String name) {
        private static GroupEntry fromGroup(InnRoomGroup group) {
            return new GroupEntry(group.getGroupId(), group.getGroupName());
        }

        private static void write(PacketByteBuf buf, GroupEntry entry) {
            buf.writeVarInt(entry.groupId());
            buf.writeString(entry.name());
        }

        private static GroupEntry read(PacketByteBuf buf) {
            return new GroupEntry(buf.readVarInt(), buf.readString());
        }
    }

    public record OpenScreenPayload(UUID innId, String innName, long balance, boolean open, List<RoomEntry> rooms, List<GroupEntry> groups) implements CustomPayload {
        public static final CustomPayload.Id<OpenScreenPayload> ID = new CustomPayload.Id<>(Identifier.of(InnMod.MOD_ID, "owner_gui_screen"));
        public static final PacketCodec<RegistryByteBuf, OpenScreenPayload> CODEC = CustomPayload.codecOf(OpenScreenPayload::write, OpenScreenPayload::read);

        private static OpenScreenPayload fromInn(Inn inn) {
            return new OpenScreenPayload(
                    inn.getInnId(),
                    inn.getDisplayName(),
                    inn.getBalance(),
                    inn.isOpen(),
                    inn.getRooms().stream().map(RoomEntry::fromRoom).toList(),
                    inn.getRoomGroups().stream().map(GroupEntry::fromGroup).toList()
            );
        }

        private static void write(OpenScreenPayload payload, PacketByteBuf buf) {
            buf.writeUuid(payload.innId());
            buf.writeString(payload.innName());
            buf.writeLong(payload.balance());
            buf.writeBoolean(payload.open());
            buf.writeCollection(payload.rooms(), RoomEntry::write);
            buf.writeCollection(payload.groups(), GroupEntry::write);
        }

        private static OpenScreenPayload read(PacketByteBuf buf) {
            UUID innId = buf.readUuid();
            String innName = buf.readString();
            long balance = buf.readLong();
            boolean open = buf.readBoolean();
            var rooms = buf.readCollection(ArrayList::new, RoomEntry::read);
            var groups = buf.readCollection(ArrayList::new, GroupEntry::read);
            return new OpenScreenPayload(innId, innName, balance, open, rooms, groups);
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record AddGroupPayload(UUID innId, String name) implements CustomPayload {
        public static final CustomPayload.Id<AddGroupPayload> ID = new CustomPayload.Id<>(Identifier.of(InnMod.MOD_ID, "owner_gui_add_group"));
        public static final PacketCodec<RegistryByteBuf, AddGroupPayload> CODEC = CustomPayload.codecOf(AddGroupPayload::write, AddGroupPayload::read);

        private static void write(AddGroupPayload payload, PacketByteBuf buf) {
            buf.writeUuid(payload.innId());
            buf.writeString(payload.name());
        }

        private static AddGroupPayload read(PacketByteBuf buf) {
            return new AddGroupPayload(buf.readUuid(), buf.readString());
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record ToggleOpenPayload(UUID innId) implements CustomPayload {
        public static final CustomPayload.Id<ToggleOpenPayload> ID = new CustomPayload.Id<>(Identifier.of(InnMod.MOD_ID, "owner_gui_toggle_open"));
        public static final PacketCodec<RegistryByteBuf, ToggleOpenPayload> CODEC = CustomPayload.codecOf(ToggleOpenPayload::write, ToggleOpenPayload::read);

        private static void write(ToggleOpenPayload payload, PacketByteBuf buf) {
            buf.writeUuid(payload.innId());
        }

        private static ToggleOpenPayload read(PacketByteBuf buf) {
            return new ToggleOpenPayload(buf.readUuid());
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record WithdrawStackPayload(UUID innId) implements CustomPayload {
        public static final CustomPayload.Id<WithdrawStackPayload> ID = new CustomPayload.Id<>(Identifier.of(InnMod.MOD_ID, "owner_gui_withdraw_stack"));
        public static final PacketCodec<RegistryByteBuf, WithdrawStackPayload> CODEC = CustomPayload.codecOf(WithdrawStackPayload::write, WithdrawStackPayload::read);

        private static void write(WithdrawStackPayload payload, PacketByteBuf buf) {
            buf.writeUuid(payload.innId());
        }

        private static WithdrawStackPayload read(PacketByteBuf buf) {
            return new WithdrawStackPayload(buf.readUuid());
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record UpdateRoomPayload(UUID innId, String innName, int roomId, String name, String introduction, int price, int bedNumber, int groupId) implements CustomPayload {
        public static final CustomPayload.Id<UpdateRoomPayload> ID = new CustomPayload.Id<>(Identifier.of(InnMod.MOD_ID, "owner_gui_update_room"));
        public static final PacketCodec<RegistryByteBuf, UpdateRoomPayload> CODEC = CustomPayload.codecOf(UpdateRoomPayload::write, UpdateRoomPayload::read);

        private static void write(UpdateRoomPayload payload, PacketByteBuf buf) {
            buf.writeUuid(payload.innId());
            buf.writeString(payload.innName());
            buf.writeVarInt(payload.roomId());
            buf.writeString(payload.name());
            buf.writeString(payload.introduction());
            buf.writeVarInt(payload.price());
            buf.writeVarInt(payload.bedNumber());
            buf.writeVarInt(payload.groupId());
        }

        private static UpdateRoomPayload read(PacketByteBuf buf) {
            return new UpdateRoomPayload(buf.readUuid(), buf.readString(), buf.readVarInt(), buf.readString(), buf.readString(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record DeleteRoomPayload(UUID innId, int roomId) implements CustomPayload {
        public static final CustomPayload.Id<DeleteRoomPayload> ID = new CustomPayload.Id<>(Identifier.of(InnMod.MOD_ID, "owner_gui_delete_room"));
        public static final PacketCodec<RegistryByteBuf, DeleteRoomPayload> CODEC = CustomPayload.codecOf(DeleteRoomPayload::write, DeleteRoomPayload::read);

        private static void write(DeleteRoomPayload payload, PacketByteBuf buf) {
            buf.writeUuid(payload.innId());
            buf.writeVarInt(payload.roomId());
        }

        private static DeleteRoomPayload read(PacketByteBuf buf) {
            return new DeleteRoomPayload(buf.readUuid(), buf.readVarInt());
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }
}
