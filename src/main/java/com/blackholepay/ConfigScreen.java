package com.blackholepay;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public final class ConfigScreen extends Screen {
    private TextFieldWidget animationField;
    private TextFieldWidget notificationField;
    private TextFieldWidget supernovaField;
    private TextFieldWidget galaxyField;
    private TextFieldWidget cosmicField;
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
                this.textRenderer, left, this.height / 2 - 100,
                fieldWidth, 20, Text.literal("Animation minimum"));
        animationField.setMaxLength(16);
        animationField.setText(Config.formatAmount(Config.amount));
        addDrawableChild(animationField);

        notificationField = new TextFieldWidget(
                this.textRenderer, left, this.height / 2 - 55,
                fieldWidth, 20, Text.literal("Notification minimum"));
        notificationField.setMaxLength(16);
        notificationField.setText(Config.formatAmount(Config.notificationAmount));
        addDrawableChild(notificationField);

        supernovaField = createAmountField(left, this.height / 2 - 10, "Supernova minimum", Config.supernovaAmount);
        galaxyField = createAmountField(left, this.height / 2 + 35, "Galaxy minimum", Config.galaxyAmount);
        cosmicField = createAmountField(left, this.height / 2 + 80, "Cosmic minimum", Config.cosmicAmount);

        addDrawableChild(ButtonWidget.builder(Text.literal("Save"), button -> saveSettings())
                .dimensions(center - 100, this.height / 2 + 116, 95, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), button -> close())
                .dimensions(center + 5, this.height / 2 + 204, 95, 20).build());
    }

    private TextFieldWidget createAmountField(int x, int y, String hint, double value) {
        TextFieldWidget field = new TextFieldWidget(this.textRenderer, x, y, 210, 20, Text.literal(hint));
        field.setMaxLength(16);
        field.setText(Config.formatAmount(value));
        addDrawableChild(field);
        return field;
    }

    private void saveSettings() {
        try {
            double animation = Config.parseAmount(animationField.getText());
            double notification = Config.parseAmount(notificationField.getText());
            double supernova = Config.parseAmount(supernovaField.getText());
            double galaxy = Config.parseAmount(galaxyField.getText());
            double cosmic = Config.parseAmount(cosmicField.getText());
            if (!Double.isFinite(animation) || !Double.isFinite(notification)
                    || !Double.isFinite(supernova) || !Double.isFinite(galaxy) || !Double.isFinite(cosmic)
                    || animation < 0 || notification < 0 || supernova < 0 || galaxy < 0 || cosmic < 0) {
                throw new NumberFormatException("Amounts must be non-negative numbers");
            }

            Config.amount = animation;
            Config.exact = false;
            Config.notificationAmount = notification;
            Config.supernovaAmount = supernova;
            Config.galaxyAmount = galaxy;
            Config.cosmicAmount = cosmic;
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
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 137, 0xFFFFFF);
        drawSectionLabel(context, "BLACK HOLE UI", height / 2 - 113);
        drawSectionLabel(context, "CORNER UI", height / 2 - 68);
        drawSectionLabel(context, "SUPERNOVA", height / 2 - 23);
        drawSectionLabel(context, "GALAXY", height / 2 + 22);
        drawSectionLabel(context, "COSMIC", height / 2 + 67);
        if (!error.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, Text.literal(error),
                    width / 2, height / 2 + 143, 0xFFFF5555);
        }
    }

    private void drawSectionLabel(DrawContext context, String label, int y) {
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(label), width / 2, y, 0xFFFFFF);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
