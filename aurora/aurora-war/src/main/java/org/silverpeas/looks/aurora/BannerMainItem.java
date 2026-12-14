package org.silverpeas.looks.aurora;

import org.silverpeas.core.admin.space.SpaceInstLight;

public class BannerMainItem {
  
  private final SpaceInstLight space;

  private final boolean dynamic;
  private final boolean megaMenu;

  public BannerMainItem(SpaceInstLight space, String mode, boolean globalDynamic, boolean mega) {
    this.space = space;
    dynamic = switch (mode) {
      case "dynamic" -> true;
      case "direct" -> false;
      default -> globalDynamic;
    };
    megaMenu = dynamic && mega;
  }

  public boolean isDynamic() {
    return dynamic;
  }

  public boolean isMegaMenu() {
    return megaMenu;
  }

  public SpaceInstLight getSpace() {
    return space;
  }

}