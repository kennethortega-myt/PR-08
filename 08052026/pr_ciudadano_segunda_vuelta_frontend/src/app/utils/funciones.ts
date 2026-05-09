export function formatNumberWithApostrophe(numberValue: number | null): string {
    if (numberValue == null) return '0';
    
    const formatted = numberValue.toLocaleString('en-US', {
      minimumFractionDigits: 0,
      maximumFractionDigits: 20
    });
    
    return formatted
      .replace(/,(\d{3},\d{3})/g, "'$1")
      .replace(/,(\d{6})/g, "'$1");
}


export function calcularEscalaVotosMax(valorMax: number): number[] {
  if (valorMax === 0) {
    return [0, 70, 140, 220, 300];
  }
  
  const escalaTotalVotos: number[] = [];
  const obtenerAgregadoPorcentual = valorMax * 0.05;
  const valorMaxTmp = valorMax + obtenerAgregadoPorcentual;
  const divisor = Math.ceil(valorMaxTmp / 4);

  for (let index = 0; index < 5; index++) {
    escalaTotalVotos.push(divisor * index);
  }
  
  return escalaTotalVotos;
}

export function calculateWithBars(votosValidados: number, escalaTotalVotos: number[]): string {
    if (escalaTotalVotos.length == 0) {
        return "0%";
    }
    const maxValue = escalaTotalVotos[escalaTotalVotos.length - 1];
    const agregado = maxValue * 0.05;
    const votoCalculado = maxValue + agregado;
    const percentage = (votosValidados / votoCalculado) * 100;
    return percentage + "%";
}

export function escalaGrafico(valorMaximo: number): number[] {
    const nuevaEscala: number[] = [];
    const cantidadEscala = 9;
    
    if (valorMaximo <= 0) {
        for (let i = 0; i <= 100; i += 10) {
            nuevaEscala.push(i);
        }
    } else {
        const multiplo = valorMaximo / cantidadEscala;        
        for (let i = 0; i <= cantidadEscala; i++) {
            nuevaEscala.push(Math.round(i * multiplo));
        }
    }    
    return nuevaEscala;
}