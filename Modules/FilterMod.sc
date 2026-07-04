FilterMod : MT_Module {
	classvar filters;
	var synths, cb;

	*initClass {

		StartUp.defer {

			filters = OrderedIdentityDictionary.new;
			filters[\BPF] =           {arg in,f,q,res,drv; BPF.ar(in,f.lag(0.1),q.reciprocal)};
			filters[\HPF] =           {arg in,f,q,res,drv; HPF.ar(in,f)};
			filters[\LPF] =           {arg in,f,q,res,drv; LPF.ar(in,f)};
			filters[\RHPF] =          {arg in,f,q,res,drv; RHPF.ar(in,f,q.reciprocal)};
			filters[\RLPF] =          {arg in,f,q,res,drv; RLPF.ar(in,f,q.reciprocal)};
			filters[\MoogFF] =        {arg in,f,q,res,drv; MoogFF.ar(in,f,res*4)};
			filters[\MoogLadder] =    {arg in,f,q,res,drv; MoogLadder.ar(in,f,res)};
			filters[\VADiodeFilter] = {arg in,f,q,res,drv; VADiodeFilter.ar(in,f,res,drv)};
			filters[\VAKorg35_LP] =   {arg in,f,q,res,drv; VAKorg35.ar(in,f,res,drv,0)};
			filters[\VAKorg35_HP] =   {arg in,f,q,res,drv; VAKorg35.ar(in,f,res,drv,1)};
			filters[\BMoog_BP] =      {arg in,f,q,res,drv; BMoog.ar(in,f,q*0.98,2,drv)};

			filters.keysValuesDo{
				arg name, filt;
				SynthDef(\MT_FilterMod_++name,{
					arg inBus, outBus, gate = 1, pauseGate = 1, cb;
					var in, sig;
					var freq, q, resonance, volAdj, overdrive;
					//0     1  2          3       4
					# freq, q, resonance, volAdj, overdrive = In.kr(cb,5);

					freq = freq.lag(0.03) * [-0.25,0.25].midiratio;
					q = q.lag(0.03);
					in = In.ar(inBus,2);
					sig = filt.(in,freq,q,resonance,overdrive);
					sig = LeakDC.ar(sig);
					sig = sig * volAdj.dbamp;
					sig = Limiter.ar(sig,-1.dbamp);
					sig = sig.softclip;

					sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
					sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
					Out.ar(outBus,sig);
				}).add;
			}
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,5);

		synths = IdentityDictionary.new;

		filters.keys.do{
			arg name;
			synths[name] = Synth.newPaused(\MT_FilterMod_++name,[\inBus,inBus_,\outBus,outBus_,\cb,cb],target);
		};

		// filter type
		MT_PopUpMenu(
			parent: this,
			identifier: \filterType,
			items: filters.keys.asArray,
			action: {
				arg pum;
				this.turnOnSynthByName(pum.item);
			}
		);

		this.addSlider(
			label: \freq,
			controlSpec: ControlSpec(20,20000,15),
			action: nil,
			initVal: 10000,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),target)
		);

		this.addSlider(
			label: \q,
			controlSpec: ControlSpec(0.5,10,\exp),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),target)
		);

		this.addSlider(
			label: \resonance,
			controlSpec: ControlSpec(0,1),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(2),target)
		);

		this.addSlider(
			label: \overdrive,
			controlSpec: ControlSpec(0,1),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(4),target)
		);

		this.addSlider(
			label: \volAdj,
			controlSpec: ControlSpec(-30,30),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(3),target)
		);

		this.finishGUI;

		saveItems[\filterType].valueAction_(0,StateSaver.active);

		action.(this);
	}

	turnOnSynthByName {
		arg nameSymbol;
		synths.keysValuesDo{
			arg name, sy;
			if(name == nameSymbol){
				sy.run(true);
				sy.set(\pauseGate,1);
			}{
				sy.set(\pauseGate,0);
			}
		}
	}

	free {
		synths.do{arg sy; sy.set(\gate,0)};
		win.close;
		this.removeAssignmentsFromHIDManager;
		cb.free;
	}

	run {
		arg bool;
		if(bool){
			defer{
				this.turnOnSynthByName(saveItems[\filterType].item);
			}
		}{
			synths.do{arg sy; sy.set(\pauseGate,0)};
		}
	}
}