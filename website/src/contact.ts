const CONTACT_ENDPOINT='https://formspree.io/f/maejlpqo';
const EMAIL_PATTERN=/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;

type StatusState='idle'|'sending'|'success'|'error';
type ValidatedField='name'|'email'|'message';

interface FormspreeFieldError{
  code?:string;
  field?:string;
  message?:string;
}

interface FormspreeResponse{
  ok?:boolean;
  error?:string;
  detail?:string;
  errors?:FormspreeFieldError[];
}

export function createContactForm(){
  const form=document.querySelector<HTMLFormElement>('#contact-form');
  if(!form)return()=>{};

  const nameInput=form.querySelector<HTMLInputElement>('#contact-name')!;
  const emailInput=form.querySelector<HTMLInputElement>('#contact-email')!;
  const topicInput=form.querySelector<HTMLSelectElement>('#contact-topic')!;
  const messageInput=form.querySelector<HTMLTextAreaElement>('#contact-message')!;
  const gotchaInput=form.querySelector<HTMLInputElement>('#contact-gotcha')!;
  const submitButton=form.querySelector<HTMLButtonElement>('.contact-submit')!;
  const submitLabel=submitButton.querySelector<HTMLSpanElement>('.contact-submit-label')!;
  const statusEl=form.querySelector<HTMLParagraphElement>('#contact-status')!;

  const inputs:Record<ValidatedField,HTMLInputElement|HTMLTextAreaElement>={
    name:nameInput,
    email:emailInput,
    message:messageInput,
  };

  const errors:Record<ValidatedField,HTMLParagraphElement>={
    name:form.querySelector<HTMLParagraphElement>('#contact-name-error')!,
    email:form.querySelector<HTMLParagraphElement>('#contact-email-error')!,
    message:form.querySelector<HTMLParagraphElement>('#contact-message-error')!,
  };

  let submitting=false;

  const setStatus=(state:StatusState,text:string)=>{
    statusEl.dataset.state=state;
    statusEl.textContent=text;
  };

  const setFieldError=(field:ValidatedField,message:string)=>{
    const input=inputs[field];
    const errorEl=errors[field];
    if(message){
      input.setAttribute('aria-invalid','true');
      errorEl.textContent=message;
    }else{
      input.removeAttribute('aria-invalid');
      errorEl.textContent='';
    }
  };

  const validateField=(field:ValidatedField):string=>{
    if(field==='name'){
      const value=nameInput.value.trim();
      if(!value)return'Please enter your name.';
      if(value.length>120)return'Please keep your name under 120 characters.';
      return'';
    }
    if(field==='email'){
      const value=emailInput.value.trim();
      if(!value)return'Please enter your email address.';
      if(!EMAIL_PATTERN.test(value))return'Please enter a valid email address.';
      return'';
    }
    const value=messageInput.value.trim();
    if(!value)return'Please enter a message.';
    if(value.length<10)return'Please write at least 10 characters so we know how to help.';
    if(value.length>3000)return'Please keep your message under 3000 characters.';
    return'';
  };

  const validateAll=()=>{
    const fields:ValidatedField[]=['name','email','message'];
    let firstInvalid:ValidatedField|undefined;
    for(const field of fields){
      const error=validateField(field);
      setFieldError(field,error);
      if(error&&!firstInvalid)firstInvalid=field;
    }
    if(firstInvalid){inputs[firstInvalid].focus();return false;}
    return true;
  };

  const onInput=(field:ValidatedField)=>()=>{
    if(inputs[field].getAttribute('aria-invalid')==='true'){
      setFieldError(field,validateField(field));
    }
  };

  const nameListener=onInput('name');
  const emailListener=onInput('email');
  const messageListener=onInput('message');

  const setBusy=(busy:boolean)=>{
    submitting=busy;
    submitButton.disabled=busy;
    form.setAttribute('aria-busy',String(busy));
    submitLabel.textContent=busy?'Sending...':'Send message';
  };

  const onSubmit=async(event:SubmitEvent)=>{
    event.preventDefault();
    if(submitting)return;
    setStatus('idle','');

    if(!validateAll()){
      setStatus('error','Please fix the highlighted fields above before sending.');
      return;
    }

    if(gotchaInput.value.trim()!==''){
      form.reset();
      setStatus('success','Message sent. Thanks for reaching out.');
      return;
    }

    const name=nameInput.value.trim().replace(/[\r\n]+/g,' ');
    const email=emailInput.value.trim().replace(/[\r\n]+/g,' ');
    const topic=topicInput.value;
    const message=messageInput.value.trim();

    setBusy(true);
    setStatus('sending','Sending your message...');

    try{
      const response=await fetch(CONTACT_ENDPOINT,{
        method:'POST',
        headers:{
          'Content-Type':'application/json',
          Accept:'application/json',
        },
        body:JSON.stringify({
          name,
          email,
          topic,
          message,
          _subject:`NOVA website — ${topic}: ${name}`,
          _gotcha:'',
        }),
      });

      const data=(await response.json().catch(()=>({}))) as FormspreeResponse;

      if(response.ok&&data.ok!==false){
        form.reset();
        setStatus('success','Message sent! Thanks for reaching out — we’ll reply to your email.');
        return;
      }

      if(Array.isArray(data.errors)&&data.errors.length>0){
        let firstField:ValidatedField|undefined;
        const formMessages:string[]=[];
        for(const item of data.errors){
          const msg=item.message?.trim();
          if(!msg)continue;
          if(item.field==='name'||item.field==='email'||item.field==='message'){
            setFieldError(item.field,msg);
            if(!firstField)firstField=item.field;
          }else{
            formMessages.push(msg);
          }
        }
        if(firstField)inputs[firstField].focus();
        setStatus('error',formMessages.join(' ')||'Please fix the highlighted fields above before sending.');
        return;
      }

      const detail=typeof data.detail==='string'?data.detail:typeof data.error==='string'?data.error:'';
      setStatus('error',detail||'Couldn’t send your message right now. Please try again in a moment.');
    }catch{
      setStatus('error','Couldn’t send your message. Please check your internet connection and try again.');
    }finally{
      setBusy(false);
    }
  };

  nameInput.addEventListener('input',nameListener);
  emailInput.addEventListener('input',emailListener);
  messageInput.addEventListener('input',messageListener);
  form.addEventListener('submit',onSubmit);

  return()=>{
    nameInput.removeEventListener('input',nameListener);
    emailInput.removeEventListener('input',emailListener);
    messageInput.removeEventListener('input',messageListener);
    form.removeEventListener('submit',onSubmit);
  };
}
