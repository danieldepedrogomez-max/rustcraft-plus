package com.rustcraft.domain.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Granular permissions assignable to custom clan roles.
 */
public enum ClanPermission {
    INVITE("Invitar jugadores", "Invite players"),
    KICK("Expulsar miembros", "Kick members"),
    MANAGE_ROLES("Crear y asignar roles", "Create & assign roles"),
    WITHDRAW("Retirar de tesorería", "Withdraw from treasury"),
    DECLARE_WAR("Declarar guerras", "Declare wars"),
    MOVE_CHEST("Mover barril del clan", "Move clan barrel"),
    MANAGE_TASKS("Crear y borrar tareas", "Create & delete tasks"),
    REVIEW_TASKS("Revisar tareas completadas", "Review completed tasks"),
    MANAGE_ANNOUNCEMENTS("Publicar y fijar anuncios", "Post & pin announcements"),
    MANAGE_RULES("Editar reglas del clan", "Edit clan rules"),
    MANAGE_UPGRADES("Desbloquear mejoras", "Unlock clan upgrades"),
    OPEN_LOCKED_CHESTS("Abrir cofres con candado", "Open locked chests"),
    PLACE_LOCKS("Colocar y quitar candados", "Place & remove locks"),
    USE_SHOP("Usar tienda del clan", "Use clan shop");

    private final String labelEs;
    private final String labelEn;

    ClanPermission(String labelEs, String labelEn) {
        this.labelEs = labelEs;
        this.labelEn = labelEn;
    }

    public String getLabel(boolean spanish) {
        return spanish ? labelEs : labelEn;
    }

    public static Set<ClanPermission> all() {
        return EnumSet.allOf(ClanPermission.class);
    }

    public static Set<ClanPermission> defaultOfficer() {
        return EnumSet.of(
                INVITE, KICK, WITHDRAW, MOVE_CHEST,
                MANAGE_TASKS, REVIEW_TASKS, MANAGE_ANNOUNCEMENTS,
                OPEN_LOCKED_CHESTS, PLACE_LOCKS, USE_SHOP
        );
    }

    public static Set<ClanPermission> defaultMember() {
        return EnumSet.of(OPEN_LOCKED_CHESTS, USE_SHOP);
    }
}
