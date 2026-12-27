package br.autoencantar;

import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;

public class AutoEncantarAddon extends MeteorAddon {
    public static final Category CATEGORY = new Category("Auto Encantar");

    @Override
    public void onRegisterCategories() {
        Modules.registerCategory(CATEGORY);
    }

    @Override
    public void onInitialize() {
        Modules.get().add(new AutoEncantar());
    }

    @Override
    public String getPackage() {
        return "br.autoencantar";
    }
}
