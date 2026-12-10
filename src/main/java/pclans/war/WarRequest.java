package pclans.war;

import pclans.model.Clan;

public record WarRequest(Clan from, Clan to, int size, long expires) {
}
