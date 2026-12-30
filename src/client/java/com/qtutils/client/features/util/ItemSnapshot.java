package com.qtutils.client.features.util;

import java.util.List;

/**
 * What an item shows, as plain data: the game classes stay out of the code that reads it.
 *
 * @param name    the display name
 * @param lore    the lore lines
 * @param id      the SkyBlock item id, or an empty string
 * @param petInfo the raw pet data of a pet item, or an empty string
 */
public record ItemSnapshot(String name, List<String> lore, String id, String petInfo) {
}
