const COLUMNS = ['A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'I', 'J']
const ROWS = [10, 9, 8, 7, 6, 5, 4, 3, 2, 1]

type Props = { lakes: readonly string[] }

/** The board as the server describes it: which squares are lakes comes from the server (I-01). */
export function Board({ lakes }: Props) {
  const lakeSet = new Set(lakes)
  return (
    <table className="board" aria-label="Board">
      <thead>
        <tr>
          <th />
          {COLUMNS.map((c) => (
            <th key={c} scope="col">{c}</th>
          ))}
        </tr>
      </thead>
      <tbody>
        {ROWS.map((r) => (
          <tr key={r}>
            <th scope="row">{r}</th>
            {COLUMNS.map((c) => {
              const square = `${c}${r}`
              const lake = lakeSet.has(square)
              return (
                <td key={square} data-square={square} className={lake ? 'lake' : 'empty'}
                    aria-label={lake ? `${square}, lake` : `${square}, empty`} />
              )
            })}
          </tr>
        ))}
      </tbody>
    </table>
  )
}
