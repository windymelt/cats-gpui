package catsgpui.examples

/** One algorithm's progress through its trace: the items as they are now, and the operations done so far. */
final case class Lane(
    algorithm: Algorithm,
    steps: IArray[Step],
    values: IArray[Int],
    done: Int = 0,
    comparisons: Int = 0,
    writes: Int = 0
):
    def finished: Boolean = done == steps.length

    /** The indexes the last operation touched, while the sort is under way. */
    def active: Set[Int] =
        if done == 0 || finished then Set.empty
        else Set(steps(done - 1).i, steps(done - 1).j)

    /** This lane after up to `count` more operations. */
    def advance(count: Int): Lane =
        val until = math.min(steps.length, done + count)
        if until == done then this
        else
            val items    = Array.from(values)
            var written  = 0
            for k <- done until until do
                val step = steps(k)
                if step.write then
                    items(step.i) = step.value
                    written += 1
            copy(
                values = IArray.unsafeFromArray(items),
                done = until,
                comparisons = comparisons + (until - done - written),
                writes = writes + written
            )
    end advance
end Lane

/** Every algorithm sorting the same data side by side. */
final case class Race(lanes: Vector[Lane], running: Boolean):

    def start: Race = copy(running = !lanes.forall(_.finished))

    /** Gives every lane the same number of further operations. */
    def advance(count: Int): Race =
        val next = lanes.map(_.advance(count))
        Race(next, running && !next.forall(_.finished))

    /** The place of a finished lane: fewer operations rank higher. */
    def rank(lane: Lane): Int = 1 + lanes.count(_.steps.length < lane.steps.length)
end Race

object Race:
    def of(data: IArray[Int]): Race =
        Race(Algorithm.values.toVector.map(a => Lane(a, a.trace(data), data)), running = false)
