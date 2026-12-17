package org.oefet.fetch.analysis

import org.oefet.fetch.quantities.Conductivity
import org.oefet.fetch.quantities.Device
import org.oefet.fetch.quantities.Gate
import org.oefet.fetch.quantities.Quantity
import org.oefet.fetch.quantities.SeebeckCoefficient
import org.oefet.fetch.quantities.Temperature
import org.oefet.fetch.quantities.Voltage
import kotlin.math.abs

object ThermoelectricPairing {

    data class Pair(
        val seebeck: SeebeckCoefficient,
        val conductivity: Conductivity
    )

    fun find(quantities: List<Quantity<*>>): List<Pair> {

        val seebecks       = quantities.filterIsInstance<SeebeckCoefficient>()
        val conductivities = quantities.filterIsInstance<Conductivity>()

        // Consume each conductivity point at most once. The previous
        // flatMap() created a Cartesian product whenever several quantities
        // were compatible, which duplicated a single gate sweep in the plot.
        val remainingConductivities = conductivities.toMutableList()

        return seebecks.mapNotNull { seebeck ->
            val index = remainingConductivities.indexOfFirst { conductivity ->
                matches(seebeck, conductivity)
            }

            if (index < 0) {
                null
            } else {
                Pair(seebeck, remainingConductivities.removeAt(index))
            }
        }

    }

    fun parametersFor(pair: Pair): List<Quantity<*>> {

        val sharedParameters = pair.seebeck.possibleParameters.filter {
            it in pair.conductivity.possibleParameters
        }

        return (pair.seebeck.parameters + pair.conductivity.parameters)
            .filter { it::class in sharedParameters }
            .distinctBy { it::class }

    }

    /**
     * Parameters used to identify a power-factor data set. Temperature is
     * deliberately excluded: it is a measured value attached to each point,
     * not a second data set for a gate-voltage sweep.
     */
    fun parametersForPowerFactor(pair: Pair): List<Quantity<*>> {

        val sharedParameters = pair.seebeck.possibleParameters.filter {
            it in pair.conductivity.possibleParameters
        }

        val parameters = (pair.seebeck.parameters + pair.conductivity.parameters)
            .filter { it::class in sharedParameters && it::class != Temperature::class }
            .distinctBy { it::class }
            .toMutableList()

        val gate = pair.seebeck.getParameter(Gate::class)?.takeIf { it.value.isFinite() }
            ?: pair.conductivity.getParameter(Gate::class)?.takeIf { it.value.isFinite() }

        if (gate != null) {
            parameters.removeIf { it::class == Voltage::class }
            if (parameters.none { it::class == Gate::class }) {
                parameters += gate
            }
        } else {
            val voltage = pair.conductivity.getParameter(Voltage::class)?.takeIf { it.value.isFinite() }
                ?: pair.seebeck.getParameter(Voltage::class)?.takeIf { it.value.isFinite() }

            if (voltage != null && parameters.none { it::class == Voltage::class }) {
                parameters += voltage
            }
        }

        return parameters

    }

    private fun matches(seebeck: SeebeckCoefficient, conductivity: Conductivity): Boolean {

        val seebeckName       = datasetName(seebeck)
        val conductivityName = datasetName(conductivity)

        // The result name identifies the data set. Do not combine unrelated
        // Seebeck and conductivity measurements even if their other metadata
        // happens to be compatible.
        if (seebeckName == null || seebeckName != conductivityName) return false

        // Temperature is measured for each result but is not the identity of a
        // point in a gate-voltage sweep. Gate is handled explicitly below so
        // that small measurement differences can use the defined tolerance.
        if (!conductivity.isCompatibleWith(seebeck, listOf(Temperature::class, Gate::class))) return false

        val seebeckGate       = gateVoltage(seebeck)
        val conductivityGate = gateVoltage(conductivity)

        // Gate voltage is preferred when both files contain it.
        if (seebeckGate != null && conductivityGate != null) {
            return sameGateVoltage(seebeckGate, conductivityGate)
        }

        // If an older file lacks gate metadata, the equal dataset name is the
        // explicit pairing key. find() consumes each conductivity once, so
        // this is a one-to-one order pairing rather than a Cartesian product.
        return true

    }

    private fun datasetName(quantity: Quantity<*>): String? {
        return quantity.getParameter(Device::class)?.value
            ?.trim()
            ?.takeIf { it.isNotEmpty() && it != "Unknown Device" }
    }

    private fun gateVoltage(quantity: Quantity<*>): Double? {

        val gate = quantity.getParameter(Gate::class)?.value
        if (gate != null && gate.isFinite()) return gate

        // Older conductivity files may store the gate voltage only in the
        // generic V attribute, which is represented by Voltage here.
        if (quantity is Conductivity) {
            val voltage = quantity.getParameter(Voltage::class)?.value
            if (voltage != null && voltage.isFinite()) return voltage
        }

        return null

    }

    private fun sameGateVoltage(first: Double, second: Double): Boolean {
        val tolerance = maxOf(1e-9, maxOf(abs(first), abs(second)) * 1e-6)
        return abs(first - second) <= tolerance
    }

}
