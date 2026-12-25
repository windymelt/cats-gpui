package catsgpui.examples

import scala.collection.mutable.ArrayBuffer

/** One operation of a sort: a comparison of the items at `i` and `j` (a read when both are the same), or a write of
  * `value` at `i`.
  */
final case class Step(i: Int, j: Int, value: Int, write: Boolean)

/** An array that records every operation a sort performs on it. */
final class Tape(data: IArray[Int]):
    private val items = Array.from(data)
    private val steps = ArrayBuffer.empty[Step]

    def size: Int = items.length

    def read(i: Int): Int =
        steps += Step(i, i, 0, write = false)
        items(i)

    def less(i: Int, j: Int): Boolean =
        steps += Step(i, j, 0, write = false)
        items(i) < items(j)

    def write(i: Int, value: Int): Unit =
        steps += Step(i, i, value, write = true)
        items(i) = value

    def swap(i: Int, j: Int): Unit =
        if i != j then
            val a = items(i)
            write(i, items(j))
            write(j, a)

    /** A value held outside the array, without recording a read. */
    def peek(i: Int): Int = items(i)

    def recorded: IArray[Step] = IArray.from(steps)
end Tape

enum Algorithm(val label: String, sort: Tape => Unit):
    case Bubble    extends Algorithm("バブル", Algorithm.bubble)
    case Insertion extends Algorithm("挿入", Algorithm.insertion)
    case Merge     extends Algorithm("マージ (in-place)", Algorithm.merge)
    case Quick     extends Algorithm("クイック", Algorithm.quick)
    case Radix     extends Algorithm("Radix (LSD)", Algorithm.radix)

    /** The operations that sort `data`, in order. */
    def trace(data: IArray[Int]): IArray[Step] =
        val tape = Tape(data)
        sort(tape)
        tape.recorded
end Algorithm

object Algorithm:

    private def bubble(t: Tape): Unit =
        var end     = t.size - 1
        var swapped = true
        while swapped && end > 0 do
            swapped = false
            for i <- 0 until end do
                if t.less(i + 1, i) then
                    t.swap(i, i + 1)
                    swapped = true
            end -= 1

    private def insertion(t: Tape): Unit =
        for i <- 1 until t.size do
            var j = i
            while j > 0 && t.less(j, j - 1) do
                t.swap(j, j - 1)
                j -= 1

    // Top-down and in place: two adjacent runs are merged by rotating the block that belongs on the other side.
    private def merge(t: Tape): Unit =
        def run(from: Int, until: Int): Unit =
            if until - from > 1 then
                val middle = (from + until) / 2
                run(from, middle)
                run(middle, until)
                join(from, middle, until)

        // Merges the sorted runs [from, middle) and [middle, until).
        def join(from: Int, middle: Int, until: Int): Unit =
            if from < middle && middle < until && t.less(middle, middle - 1) then
                if until - from == 2 then t.swap(from, middle)
                else
                    val (start, end) =
                        if middle - from >= until - middle then
                            val start = (from + middle) / 2
                            (start, firstWhere(middle, until)(k => !t.less(k, start)))
                        else
                            val end = (middle + until) / 2
                            (firstWhere(from, middle)(k => t.less(end, k)), end)
                    reverse(start, middle)
                    reverse(middle, end)
                    reverse(start, end)
                    val joined = start + (end - middle)
                    join(from, start, joined)
                    join(joined, end, until)

        // The first index in [from, until) that satisfies a predicate false then true along the range, or until.
        def firstWhere(from: Int, until: Int)(holds: Int => Boolean): Int =
            var low  = from
            var high = until
            while low < high do
                val probe = (low + high) / 2
                if holds(probe) then high = probe else low = probe + 1
            low

        def reverse(from: Int, until: Int): Unit =
            for k <- 0 until (until - from) / 2 do t.swap(from + k, until - 1 - k)

        run(0, t.size)

    private def quick(t: Tape): Unit =
        def run(low: Int, high: Int): Unit =
            if low < high then
                t.swap((low + high) / 2, high)
                var store = low
                for i <- low until high do
                    if t.less(i, high) then
                        t.swap(i, store)
                        store += 1
                t.swap(store, high)
                run(low, store - 1)
                run(store + 1, high)
        run(0, t.size - 1)

    // Base 10, for non-negative values.
    private def radix(t: Tape): Unit =
        val largest = (0 until t.size).map(t.peek).maxOption.getOrElse(0)
        var place   = 1
        while largest / place > 0 do
            val buckets = Array.fill(10)(ArrayBuffer.empty[Int])
            for i <- 0 until t.size do
                val v = t.read(i)
                buckets(v / place % 10) += v
            for (v, i) <- buckets.iterator.flatten.zipWithIndex do t.write(i, v)
            place *= 10
end Algorithm
