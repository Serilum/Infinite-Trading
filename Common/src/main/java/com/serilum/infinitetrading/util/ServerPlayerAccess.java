package com.serilum.infinitetrading.util;

import net.minecraft.world.item.trading.MerchantOffers;

public interface ServerPlayerAccess {
	int infiniteTrading_getLastMerchantLevel();
	MerchantOffers infiniteTrading$getOffersOnClient(int containerId);
}
