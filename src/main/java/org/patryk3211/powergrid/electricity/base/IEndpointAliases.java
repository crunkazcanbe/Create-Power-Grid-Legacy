package org.patryk3211.powergrid.electricity.base;

import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;

import java.util.Collection;

/**
 * Implemented by an IElectricEntity whose terminals can be reached at other block positions than its own (multi-block
 * parts such as the HV switch's second half or the medium transformer's top blocks). WorldNetworks (de)activates the
 * wires stored on those endpoints together with the device's own ones.
 */
public interface IEndpointAliases {
    Collection<BlockWireEndpoint> aliasEndpoints(int terminal);
}
