package com.serilum.infinitetrading.util;

import com.serilum.infinitetrading.config.ConfigHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

public class Util {
	public static boolean hasInfiniteTrades(Merchant merchant) {
		if (merchant instanceof Villager villager) {
			if (villager.getVillagerData().getLevel() < ConfigHandler.minimumVillagerLevel) {
				return false;
			}
			return ConfigHandler.villagerInfiniteTrades;
		}
		else if (merchant instanceof WanderingTrader) {
			return ConfigHandler.wanderingTraderInfiniteTrades;
		}
		return ConfigHandler.moddedTraderInfiniteTrades;
	}

	public static boolean hasTradeLimit() {
		return ConfigHandler.tradeUsesMultiplier > 0;
	}

	public static int getTradeLimit(MerchantOffer offer) {
		return Math.max(1, (int)Math.ceil(offer.getMaxUses() * ConfigHandler.tradeUsesMultiplier));
	}

	public static boolean hasReachedTradeLimit(MerchantOffer offer) {
		if (!hasTradeLimit()) {
			return false;
		}
		return offer.getUses() >= getTradeLimit(offer);
	}

	public static boolean isOutOfStock(Merchant merchant, MerchantOffer offer) {
		if (hasReachedTradeLimit(offer)) {
			return true;
		}

		Player tradingPlayer = merchant.getTradingPlayer();
		if (tradingPlayer instanceof ServerPlayer serverPlayer && TradeLoops.isLimitedForPlayer(serverPlayer, offer)) {
			return TradeLoops.getLimitedUses(serverPlayer, offer) >= offer.getMaxUses();
		}
		return false;
	}

	public static int getMaxUsesAsSeenByPlayer(MerchantOffer offer) {
		if (hasTradeLimit()) {
			return getTradeLimit(offer);
		}

		return Integer.MAX_VALUE;
	}

	public static MerchantOffer getOfferAsSeenByPlayer(ServerPlayer serverPlayer, MerchantOffer offer) {
		MerchantOffer offerCopy = new MerchantOffer(offer.createTag());

		Merchant owner = ((MerchantOfferAccess) offer).infiniteTrading_getMerchantOfferOwner();
		if (owner == null || !hasInfiniteTrades(owner)) {
			return offerCopy;
		}

		if (!hasReachedTradeLimit(offer) && TradeLoops.isLimitedForPlayer(serverPlayer, offer)) {
			((MerchantOfferAccess) offerCopy).infiniteTrading_setUses(Math.min(TradeLoops.getLimitedUses(serverPlayer, offer), offer.getMaxUses()));
			return offerCopy;
		}

		((MerchantOfferAccess) offerCopy).infiniteTrading$setMaxUses(getMaxUsesAsSeenByPlayer(offer));
		return offerCopy;
	}

	public static MerchantOffers getOffersAsSeenByPlayer(ServerPlayer serverPlayer, MerchantOffers offers) {
		MerchantOffers offersAsSeenByPlayer = new MerchantOffers();
		for (MerchantOffer offer : offers) {
			offersAsSeenByPlayer.add(getOfferAsSeenByPlayer(serverPlayer, offer));
		}
		return offersAsSeenByPlayer;
	}

	public static MerchantOffers copyOffers(MerchantOffers offers) {
		MerchantOffers offersCopy = new MerchantOffers();

		for (MerchantOffer offer : offers) {
			offersCopy.add(new MerchantOffer(offer.createTag()));
		}

		return offersCopy;
	}

	public static boolean isShownAsOnClient(MerchantOffers offersAsSeenByPlayer, MerchantOffers offersOnClient) {
		for (int i = 0; i < offersAsSeenByPlayer.size(); i++) {
			MerchantOffer offerAsSeen = offersAsSeenByPlayer.get(i);
			MerchantOffer offerOnClient = offersOnClient.get(i);
			if (offerAsSeen.getUses() != offerOnClient.getUses() || offerAsSeen.getMaxUses() != offerOnClient.getMaxUses()) {
				return false;
			}
		}

		return true;
	}

	public static void updateOffersOnClient(ServerPlayer serverPlayer, Merchant merchant, MerchantOffer tradedOffer) {
		MerchantOffers offers = merchant.getOffers();
		MerchantOffers offersOnClient = ((ServerPlayerAccess) serverPlayer).infiniteTrading$getOffersOnClient(serverPlayer.containerMenu.containerId);
		int tradedOfferIndex = offers.indexOf(tradedOffer);
		if (offersOnClient == null || offersOnClient.size() != offers.size() || tradedOfferIndex < 0) {
			syncMerchantOffersToClient(serverPlayer, merchant);
			return;
		}

		offersOnClient.get(tradedOfferIndex).increaseUses();
		if (!isShownAsOnClient(getOffersAsSeenByPlayer(serverPlayer, offers), offersOnClient)) {
			syncMerchantOffersToClient(serverPlayer, merchant);
		}
	}

	public static void repairMaxUsesSavedByVersion4(MerchantOffer offer) {
		// Older versions saved maxUses as Integer.MAX_VALUE
		if (offer.getMaxUses() != Integer.MAX_VALUE) {
			return;
		}

		((MerchantOfferAccess) offer).infiniteTrading$setMaxUses(12);
	}

	public static int getUpdatedDemand(int demand, int uses, int maxUses) {
		long updatedDemand = (long)demand + uses - ((long)maxUses - uses);
		return (int)Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, updatedDemand));
	}

	public static void syncMerchantOffersToClient(ServerPlayer serverPlayer, Merchant merchant) {
		int level = ((ServerPlayerAccess) serverPlayer).infiniteTrading_getLastMerchantLevel();
		if (merchant instanceof Villager villager) {
			level = villager.getVillagerData().getLevel();
		}

		serverPlayer.sendMerchantOffers(
			serverPlayer.containerMenu.containerId,
			merchant.getOffers(),
			level,
			merchant.getVillagerXp(),
			merchant.showProgressBar(),
			merchant.canRestock()
		);
	}
}