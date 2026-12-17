package org.oefet.fetch.quantities

import kotlin.reflect.KClass

class PowerFactor(
    override val value: Double,
    override val error: Double,
    override val parameters: List<Quantity<*>> = emptyList(),
    override val possibleParameters: List<KClass<out Quantity<*>>> = emptyList()
) : DoubleQuantity {

    override val name   = "Power Factor"
    override val symbol = "PF"
    override val unit   = "W/mK^2"
    override val important = false

}
