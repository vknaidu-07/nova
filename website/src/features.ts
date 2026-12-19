/** An isolated visual preview; never reads sensors, connects to NOVA or sends PC input. */
export function createFeaturePreview(){
  const slider=document.querySelector<HTMLInputElement>('#feature-steer')!;
  const rotor=document.querySelector<SVGGElement>('.feature-wheel-rotor')!;
  const output=document.querySelector<HTMLOutputElement>('#feature-steer-value')!;
  const update=()=>{
    const angle=Number(slider.value);
    rotor.style.transform=`rotate(${angle}deg)`;
    const label=angle===0?'Centered':`${Math.abs(angle)}° ${angle<0?'left':'right'}`;
    output.textContent=label;slider.setAttribute('aria-valuetext',label);
  };
  slider.addEventListener('input',update);update();
  return()=>slider.removeEventListener('input',update);
}
