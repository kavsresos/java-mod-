package com.blackholepay;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public final class ConfigScreen extends Screen {
    private TextFieldWidget animationField;
    private TextFieldWidget notificationField;
    private String error = "";

    public ConfigScreen() {
        super(Text.literal("Black Hole Pay Settings"));
    }

    @Override
    protected void init() {
        int center = this.width / 2;
        int fieldWidth = 210;
        int left = center - fieldWidth / 2;

        animationField = new TextFieldWidget(
                this.textRenderer, left, this.height / 2 - 35,
                fieldWidth, 20, Text.literal("Animation minimum"));
        animationField.setMaxLength(16);
        animationField.setText(Config.formatAmount(Config.amount));
        addDrawableChild(animationField);

        notificationField = new TextFieldWidget(
                this.textRenderer, left, this.height / 2 + 38,
                fieldWidth, 20, Text.literal("Notification minimum"));
        notificationField.setMaxLength(16);
        notificationField.setText(Config.formatAmount(Config.notificationAmount));
        addDrawableChild(notificationField);

        addDrawableChild(ButtonWidget.builder(Text.literal("Save"), button -> saveSettings())
                .dimensions(center - 100, this.height / 2 + 88, 95, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), button -> close())
                .dimensions(center + 5, this.height / 2 + 88, 95, 20).build());
    }

    private void saveSettings() {
        try {
            double animation = Config.parseAmount(animationField.getText());
            double notification = Config.parseAmount(notificationField.getText());
            if (!Double.isFinite(animation) || !Double.isFinite(notification)
                    || animation < 0 || notification < 0) {
                throw new NumberFormatException("Amounts must be non-negative numbers");
            }

            Config.amount = animation;
            Config.exact = false;
            Config.notificationAmount = notification;
            Config.save();
            close();
        } catch (NumberFormatException e) {
            error = "Use amounts like 10, 1k, 1m, 1b, or 1t.";
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 105, 0xFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("ANIMATION SETTINGS - Minimum amount ($)"),
                width / 2, height / 2 - 58, 0xFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("CORNER NOTIFICATION SETTINGS - Minimum amount ($)"),
                width / 2, height / 2 + 15, 0xFFFFFF);
        if (!error.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, Text.literal(error),
                    width / 2, height / 2 + 116, 0xFFFF5555);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
