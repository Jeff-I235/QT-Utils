package com.qtutils;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The common entrypoint. QTUtils is a client mod, so this only holds the id and the logger. */
public class QTUtils implements ModInitializer {

	/** The mod id, also the config namespace. */
	public static final String MOD_ID = "qtutils";

	/** The logger, named after the mod id so log lines are easy to find. */
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		//Nothing to set up here: every feature starts from the client entrypoint
	}

	/**
	 * Builds an identifier in the QTUtils namespace.
	 *
	 * @param path the path inside the namespace
	 * @return the identifier
	 */
	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
