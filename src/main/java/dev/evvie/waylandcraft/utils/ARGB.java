package dev.evvie.waylandcraft.utils;

import net.minecraft.util.Mth;

// Helper functions for packed ARGB colors
public class ARGB {
	
	private static int channel(float value) {
		return Mth.floor(value * 255.0f);
	}
	
	public static int color(int a, int r, int g, int b) {
		return a << 24 | r << 16 | g << 8 | b;
	}
	
	public static int color(int r, int g, int b) {
		return color(255, r, g, b);
	}
	
	public static int color(int alpha, int rgb) {
		return alpha << 24 | rgb & 0xffffff;
	}
	
	public static int color(float alpha, int rgb) {
		return color(channel(alpha), rgb);
	}
	
	public static int white(float alpha) {
		return color(alpha, 0xffffff);
	}
	
	public static int black(float alpha) {
		return color(alpha, 0x000000);
	}
	
	public static int gray(float brightness) {
		int c = channel(brightness);
		return color(c, c, c);
	}
	
}
