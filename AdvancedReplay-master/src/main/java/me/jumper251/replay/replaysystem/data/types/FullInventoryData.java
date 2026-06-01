package me.jumper251.replay.replaysystem.data.types;

import org.bukkit.inventory.ItemStack;

public class FullInventoryData extends PacketData {

    private static final long serialVersionUID = -2503628263212268011L;

    private SerializableItemStack[] contents;

    public FullInventoryData(SerializableItemStack[] contents) {
        this.contents = contents;
    }

    public static FullInventoryData fromContents(ItemStack[] contents) {
        if (contents == null) {
            return new FullInventoryData(null);
        }

        SerializableItemStack[] serialized = new SerializableItemStack[contents.length];
        for (int i = 0; i < contents.length; i++) {
            ItemStack stack = contents[i];
            serialized[i] = stack != null ? SerializableItemStack.fromItemStack(stack) : null;
        }

        return new FullInventoryData(serialized);
    }

    public SerializableItemStack[] getContents() {
        return contents;
    }
}
